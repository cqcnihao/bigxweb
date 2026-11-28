<template>
  <div class="bpmn-diagram" v-loading="loading">
    <div v-if="error" class="diagram-error">
      <el-empty :description="error" />
    </div>
    <svg
      v-else
      ref="svgRef"
      class="diagram-svg"
      :viewBox="viewBox"
      xmlns="http://www.w3.org/2000/svg"
      @mouseleave="hoverNode = null"
    >
      <defs>
        <marker id="arrow-default" markerWidth="10" markerHeight="8" refX="9" refY="4" orient="auto">
          <path d="M0,0 L10,4 L0,8 Z" fill="#94a3b8" />
        </marker>
        <marker id="arrow-completed" markerWidth="10" markerHeight="8" refX="9" refY="4" orient="auto">
          <path d="M0,0 L10,4 L0,8 Z" fill="#16a34a" />
        </marker>
        <marker id="arrow-active" markerWidth="10" markerHeight="8" refX="9" refY="4" orient="auto">
          <path d="M0,0 L10,4 L0,8 Z" fill="#f97316" />
        </marker>
      </defs>

      <!-- 连线 -->
      <g v-for="edge in edges" :key="'e-' + edge.id">
        <polyline
          :points="edge.points"
          fill="none"
          :stroke="edgeStrokeColor(edge)"
          stroke-width="1.8"
          :marker-end="'url(#arrow-' + edgeState(edge) + ')'"
          style="cursor: pointer"
        />
      </g>

      <!-- 节点 -->
      <g
        v-for="node in nodes"
        :key="'n-' + node.id"
        class="diagram-node"
        @mouseenter="hoverNode = { id: node.id, type: 'node' }"
        style="cursor: pointer"
      >
        <template v-if="node.kind === 'event'">
          <circle
            :cx="node.x + node.w / 2" :cy="node.y + node.h / 2"
            :r="Math.min(node.w, node.h) / 2 - 2"
            :fill="nodeFill(node)" :stroke="nodeStroke(node)" stroke-width="2"
          />
          <circle
            v-if="isEnd(node.type)"
            :cx="node.x + node.w / 2" :cy="node.y + node.h / 2"
            :r="Math.min(node.w, node.h) / 2 - 8"
            :fill="nodeStroke(node)"
          />
        </template>
        <template v-else-if="node.kind === 'gateway'">
          <rect
            :x="node.x" :y="node.y" :width="node.w" :height="node.h"
            rx="4" fill="transparent" stroke="none"
          />
          <path
            :d="diamondPath(node)"
            :fill="nodeFill(node)" :stroke="nodeStroke(node)" stroke-width="2"
          />
          <text
            :x="node.x + node.w / 2" :y="node.y + node.h / 2 + 5"
            text-anchor="middle" font-size="14" :fill="nodeStroke(node)"
          >{{ gatewayMark(node.type) }}</text>
        </template>
        <template v-else>
          <rect
            :x="node.x" :y="node.y" :width="node.w" :height="node.h"
            rx="8" :fill="nodeFill(node)" :stroke="nodeStroke(node)" stroke-width="2"
          />
          <!-- 任务角标 -->
          <rect :x="node.x" :y="node.y" :width="20" :height="16" rx="3" fill="#64748b" opacity="0.85" />
          <text :x="node.x + 10" :y="node.y + 12.5" text-anchor="middle" font-size="10" fill="#fff">
            {{ taskIcon(node.type) }}
          </text>
        </template>

        <!-- 节点名称 -->
        <text
          v-if="node.name"
          :x="node.x + node.w / 2"
          :y="node.y + node.h + 14"
          text-anchor="middle" font-size="12" fill="#334155"
        >{{ trimName(node.name) }}</text>
      </g>

      <!-- 悬浮提示 -->
      <foreignObject v-if="hoverInfo" :x="hoverInfo.x" :y="hoverInfo.y - 46" width="340" height="40">
        <div class="diagram-tip">{{ hoverInfo.text }}</div>
      </foreignObject>
    </svg>

    <div class="diagram-legend">
      <span><i class="dot dot-active"></i> 当前节点</span>
      <span><i class="dot dot-completed"></i> 已完成</span>
      <span><i class="dot dot-default"></i> 未执行</span>
    </div>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'

const props = defineProps({
  /** ProcessDiagramVO：bpmnXml + activeNodeIds/completedNodeIds + activeNodes */
  diagram: { type: Object, required: true },
  loading: { type: Boolean, default: false }
})

const svgRef = ref(null)
const error = ref('')
const hoverNode = ref(null)

function localName(el) {
  return (el.tagName || '').split(':').pop()
}

function attr(el, name) {
  // 兼容带命名空间前缀的属性（bpmnElement / di:xxx）
  for (const a of el.attributes || []) {
    if (a.name === name || a.name.split(':').pop() === name) return a.value
  }
  return null
}

function findByLocal(root, local, out = []) {
  for (const child of root.children || []) {
    if (localName(child) === local) out.push(child)
    findByLocal(child, local, out)
  }
  return out
}

function nodeSize(type) {
  if (type.endsWith('Event')) return { w: 36, h: 36 }
  if (type.endsWith('Gateway')) return { w: 50, h: 50 }
  if (type === 'subProcess' || type === 'callActivity') return { w: 130, h: 80 }
  return { w: 110, h: 70 }
}

/**
 * 无 DI 时的自动布局：按 sequenceFlow 做最长路径分层，层内垂直排列，
 * 连线取节点中心连线（直线）。节点数一般 < 30，松弛 N 轮足够收敛。
 */
function buildAutoLayout(processEls, semantics) {
  const flows = []
  const nodeIds = new Set()
  for (const p of processEls || []) {
    for (const child of p.children || []) {
      const t = localName(child)
      const id = child.getAttribute('id')
      if (!id) continue
      if (t === 'sequenceFlow') {
        flows.push({ id, sourceRef: child.getAttribute('sourceRef'), targetRef: child.getAttribute('targetRef') })
      } else if (!['laneSet', 'extensionElements', 'documentation', 'ioSpecification'].includes(t)) {
        nodeIds.add(id)
      }
    }
  }
  if (!nodeIds.size) throw new Error('BPMN XML 中未找到流程节点')

  // 入度统计 + 最长路径松弛分层（有环时循环上限兜底，剩余节点归入第 0 层）
  const incoming = {}
  for (const f of flows) {
    if (nodeIds.has(f.targetRef)) incoming[f.targetRef] = (incoming[f.targetRef] || 0) + 1
  }
  const layerOf = {}
  for (const id of nodeIds) layerOf[id] = incoming[id] ? null : 0
  for (let i = 0; i < nodeIds.size; i++) {
    let changed = false
    for (const f of flows) {
      if (layerOf[f.sourceRef] != null && (layerOf[f.targetRef] == null || layerOf[f.targetRef] < layerOf[f.sourceRef] + 1)) {
        layerOf[f.targetRef] = layerOf[f.sourceRef] + 1
        changed = true
      }
    }
    if (!changed) break
  }
  for (const id of nodeIds) if (layerOf[id] == null) layerOf[id] = 0

  // 分层排布：层列横排，层内节点垂直堆叠
  const byLayer = {}
  for (const id of nodeIds) (byLayer[layerOf[id]] = byLayer[layerOf[id]] || []).push(id)
  const shapes = []
  for (const layer of Object.keys(byLayer).map(Number).sort((a, b) => a - b)) {
    byLayer[layer].forEach((id, idx) => {
      const sem = semantics[id] || { type: 'task', name: '' }
      const s = nodeSize(sem.type)
      shapes.push({ id, type: sem.type, name: sem.name, x: 40 + layer * 190, y: 50 + idx * 140, w: s.w, h: s.h })
    })
  }
  const pos = {}
  for (const s of shapes) pos[s.id] = { cx: s.x + s.w / 2, cy: s.y + s.h / 2 }
  const edges = flows
    .filter(f => pos[f.sourceRef] && pos[f.targetRef])
    .map(f => ({ id: f.id, points: pos[f.sourceRef].cx + ',' + pos[f.sourceRef].cy + ' ' + pos[f.targetRef].cx + ',' + pos[f.targetRef].cy }))
  return { shapes, edges }
}

/** 解析 BPMN XML 的 DI（BPMNShape/BPMNEdge）与语义元素 */
const parsed = computed(() => {
  error.value = ''
  if (!props.diagram?.bpmnXml) return { shapes: [], edges: [] }
  try {
    const doc = new DOMParser().parseFromString(props.diagram.bpmnXml, 'application/xml')
    if (doc.querySelector('parsererror')) throw new Error('BPMN XML 解析失败')

    // 语义层：id → { type, name }
    const semantics = {}
    for (const el of findByLocal(doc.documentElement, 'process')) {
      for (const child of el.children || []) {
        const id = child.getAttribute('id')
        if (id) semantics[id] = { type: localName(child), name: child.getAttribute('name') || '' }
      }
    }

    const plane = findByLocal(doc.documentElement, 'BPMNPlane')[0]
    if (!plane) {
      // 兜底：XML 无 BPMNDiagram（DI）时按拓扑顺序自动布局（语义层信息完整即可画图）
      const processEls = findByLocal(doc.documentElement, 'process')
      return buildAutoLayout(processEls, semantics)
    }

    const shapes = []
    for (const s of findByLocal(plane, 'BPMNShape')) {
      const bounds = findByLocal(s, 'Bounds')[0]
      const ref = attr(s, 'bpmnElement')
      if (!bounds || !ref) continue
      const sem = semantics[ref] || { type: 'task', name: '' }
      shapes.push({
        id: ref,
        x: parseFloat(bounds.getAttribute('x')),
        y: parseFloat(bounds.getAttribute('y')),
        w: parseFloat(bounds.getAttribute('width')),
        h: parseFloat(bounds.getAttribute('height')),
        type: sem.type,
        name: sem.name
      })
    }

    const edges = []
    for (const e of findByLocal(plane, 'BPMNEdge')) {
      const ref = attr(e, 'bpmnElement')
      const wps = findByLocal(e, 'waypoint')
      if (!ref || wps.length < 2) continue
      edges.push({
        id: ref,
        points: wps.map(w => parseFloat(w.getAttribute('x')) + ',' + parseFloat(w.getAttribute('y'))).join(' ')
      })
    }
    return { shapes, edges }
  } catch (e) {
    error.value = e.message || 'BPMN XML 解析失败'
    return { shapes: [], edges: [] }
  }
})

const activeIds = computed(() => new Set(props.diagram?.activeNodeIds || []))
const completedIds = computed(() => new Set(props.diagram?.completedNodeIds || []))
const activeNodesInfo = computed(() => {
  const m = {}
  for (const n of props.diagram?.activeNodes || []) m[n.nodeId] = n
  return m
})

const nodes = computed(() => parsed.value.shapes.map(s => ({ ...s, kind: shapeKind(s.type) })))
const edges = computed(() => parsed.value.edges)

function shapeKind(type) {
  if (type.endsWith('Event')) return 'event'
  if (type.endsWith('Gateway')) return 'gateway'
  return 'activity'
}
function isEnd(type) { return type === 'endEvent' || type === 'terminateEndEvent' }
function gatewayMark(type) {
  if (type === 'parallelGateway') return '+'
  if (type === 'inclusiveGateway') return 'O'
  if (type === 'eventGateway') return '!'
  return 'X'
}
function taskIcon(type) {
  const map = { userTask: '👤', serviceTask: '⚙', scriptTask: '📜', manualTask: '✋', businessRuleTask: '📋', receiveTask: '📥', callActivity: '🔗', sendTask: '📤' }
  return map[type] || '•'
}

function nodeState(node) {
  if (activeIds.value.has(node.id)) return 'active'
  if (completedIds.value.has(node.id)) return 'completed'
  return 'default'
}
function edgeState(edge) {
  if (activeIds.value.has(edge.id)) return 'active'
  if (completedIds.value.has(edge.id)) return 'completed'
  return 'default'
}
function nodeFill(node) {
  return nodeState(node) === 'active' ? '#fff7ed' : nodeState(node) === 'completed' ? '#f0fdf4' : '#ffffff'
}
function nodeStroke(node) {
  return nodeState(node) === 'active' ? '#f97316' : nodeState(node) === 'completed' ? '#16a34a' : '#94a3b8'
}
function edgeStrokeColor(edge) {
  return edgeState(edge) === 'active' ? '#f97316' : edgeState(edge) === 'completed' ? '#16a34a' : '#94a3b8'
}
function diamondPath(node) {
  const cx = node.x + node.w / 2
  const cy = node.y + node.h / 2
  const r = Math.min(node.w, node.h) / 2 - 2
  return 'M' + (cx - r) + ',' + cy + ' L' + cx + ',' + (cy - r) + ' L' + (cx + r) + ',' + cy + ' L' + cx + ',' + (cy + r) + ' Z'
}
function trimName(name) {
  return name && name.length > 12 ? name.slice(0, 12) + '…' : (name || '')
}

const viewBox = computed(() => {
  if (!nodes.value.length) return '0 0 800 400'
  let minX = Infinity, minY = Infinity, maxX = -Infinity, maxY = -Infinity
  for (const n of nodes.value) {
    minX = Math.min(minX, n.x)
    minY = Math.min(minY, n.y)
    maxX = Math.max(maxX, n.x + n.w)
    maxY = Math.max(maxY, n.y + n.h + 20)
  }
  for (const e of edges.value) {
    for (const p of e.points.split(' ')) {
      const [x, y] = p.split(',').map(Number)
      minX = Math.min(minX, x)
      minY = Math.min(minY, y)
      maxX = Math.max(maxX, x)
      maxY = Math.max(maxY, y)
    }
  }
  const pad = 30
  return (minX - pad) + ' ' + (minY - pad) + ' ' + (maxX - minX + pad * 2) + ' ' + (maxY - minY + pad * 2)
})

const hoverInfo = computed(() => {
  if (!hoverNode.value || hoverNode.value.type !== 'node') return null
  const node = nodes.value.find(n => n.id === hoverNode.value.id)
  if (!node) return null
  const info = activeNodesInfo.value[node.id]
  let text = node.name || node.id
  if (info) {
    text = (info.nodeName || node.name || node.id)
    if (info.assignee) text += '　办理人: ' + info.assignee
    else if (info.candidateGroups) text += '　候选组: ' + info.candidateGroups
    else if (info.candidateUsers) text += '　候选用户: ' + info.candidateUsers
  } else if (completedIds.value.has(node.id)) {
    text += '　(已完成)'
  }
  return { x: node.x + node.w / 2 - 170, y: node.y, text }
})
</script>

<style scoped>
.bpmn-diagram {
  width: 100%;
  overflow: auto;
  min-height: 300px;
}
.diagram-svg {
  width: 100%;
  min-height: 300px;
  background: #fafbfc;
  border: 1px solid #e2e8f0;
  border-radius: 6px;
}
.diagram-tip {
  background: rgba(15, 23, 42, 0.92);
  color: #fff;
  font-size: 12px;
  line-height: 34px;
  padding: 3px 12px;
  border-radius: 6px;
  white-space: nowrap;
}
.diagram-legend {
  display: flex;
  gap: 18px;
  margin-top: 8px;
  font-size: 12px;
  color: #64748b;
}
.dot {
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: 2px;
  margin-right: 4px;
  vertical-align: -1px;
}
.dot-active { background: #f97316; }
.dot-completed { background: #16a34a; }
.dot-default { background: #94a3b8; }
.diagram-error { padding: 20px; }
</style>
