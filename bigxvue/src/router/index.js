import { createRouter, createWebHashHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useDictStore } from '@/stores/dict'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/Login.vue'),
    meta: { title: '登录', public: true }
  },
  {
    path: '/',
    component: () => import('@/layouts/MainLayout.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/Dashboard.vue'),
        meta: { title: '首页', icon: 'Odometer' }
      },
      {
        path: 'profile',
        name: 'Profile',
        component: () => import('@/views/auth/Profile.vue'),
        meta: { title: '个人信息', icon: 'User' }
      },
      {
        path: 'ai/chat',
        name: 'AiChat',
        component: () => import('@/views/AiChat.vue'),
        meta: { title: 'AI 对话', icon: 'MagicStick', group: '业务管理' }
      },
      {
        path: 'product',
        name: 'Product',
        component: () => import('@/views/ProductList.vue'),
        meta: { title: '产品管理', icon: 'Goods', group: '业务管理', permission: 'business:product:view' }
      },
      {
        path: 'order',
        name: 'Order',
        component: () => import('@/views/OrderList.vue'),
        meta: { title: '订单管理', icon: 'Tickets', group: '业务管理', permission: 'business:order:view' }
      },
      {
        path: 'invoice',
        name: 'Invoice',
        component: () => import('@/views/InvoiceList.vue'),
        meta: { title: '发票管理', icon: 'Document', group: '业务管理', permission: 'business:invoice:view' }
      },
      {
        path: 'ocr',
        name: 'OcrDemo',
        component: () => import('@/views/business/OcrDemo.vue'),
        meta: { title: '离网 OCR 识别', icon: 'View', group: '业务管理' }
      },

      {
        path: 'auth/user',
        name: 'AuthUser',
        component: () => import('@/views/auth/UserList.vue'),
        meta: { title: '用户管理', icon: 'User', group: '系统管理', permission: 'auth:user:list' }
      },
      {
        path: 'auth/role',
        name: 'AuthRole',
        component: () => import('@/views/auth/RoleList.vue'),
        meta: { title: '角色管理', icon: 'UserFilled', group: '系统管理', permission: 'auth:role:list' }
      },
      {
        path: 'auth/perm',
        name: 'AuthPerm',
        component: () => import('@/views/auth/PermList.vue'),
        meta: { title: '权限码管理', icon: 'Lock', group: '系统管理', permission: 'auth:perm:list' }
      },
      {
        path: 'auth/menu',
        name: 'AuthMenu',
        component: () => import('@/views/auth/MenuList.vue'),
        meta: { title: '菜单管理', icon: 'Menu', group: '系统管理', permission: 'auth:menu:list' }
      },
      {
        path: 'auth/dept',
        name: 'AuthDept',
        component: () => import('@/views/auth/DeptList.vue'),
        meta: { title: '部门管理', icon: 'OfficeBuilding', group: '系统管理', permission: 'auth:dept:list' }
      },
      {
        path: 'auth/post',
        name: 'AuthPost',
        component: () => import('@/views/auth/PostList.vue'),
        meta: { title: '岗位管理', icon: 'Suitcase', group: '系统管理', permission: 'auth:post:list' }
      },
      {
        path: 'auth/online',
        name: 'AuthOnline',
        component: () => import('@/views/auth/OnlineList.vue'),
        meta: { title: '在线管理', icon: 'Monitor', group: '系统管理', permission: 'auth:online:list' }
      },
      {
        path: 'auth/loginlog',
        name: 'AuthLoginLog',
        component: () => import('@/views/auth/LoginLog.vue'),
        meta: { title: '登录日志', icon: 'DocumentChecked', group: '系统管理', permission: 'auth:loginlog:list' }
      },
      {
        path: 'auth/oplog',
        name: 'AuthOpLog',
        component: () => import('@/views/auth/OpLogList.vue'),
        meta: { title: '操作日志', icon: 'Memo', group: '系统管理', permission: 'auth:oplog:list' }
      },
      {
        path: 'auth/dict',
        name: 'AuthDict',
        component: () => import('@/views/auth/DictList.vue'),
        meta: { title: '字典管理', icon: 'Collection', group: '系统管理', permission: 'auth:dict:list' }
      },
      {
        path: 'auth/calendar',
        name: 'AuthCalendar',
        component: () => import('@/views/auth/CalendarList.vue'),
        meta: { title: '日历与节假日', icon: 'Calendar', group: '系统管理', permission: 'auth:calendar:list' }
      },
      {
        path: 'auth/file-upload',
        name: 'AuthFileUpload',
        component: () => import('@/views/auth/FileUpload.vue'),
        meta: { title: '文件上传', icon: 'Upload', group: '系统管理', permission: 'file:upload:list' }
      },

      {
        path: 'flow/definition',
        name: 'FlowDefinition',
        component: () => import('@/views/flow/DefinitionList.vue'),
        meta: { title: '流程定义', icon: 'Share', group: '流程引擎', permission: 'flow:definition:list' }
      },
      {
        path: 'flow/instance',
        name: 'FlowInstance',
        component: () => import('@/views/flow/InstanceList.vue'),
        meta: { title: '流程实例', icon: 'Connection', group: '流程引擎', permission: 'flow:instance:list' }
      },
      {
        path: 'flow/task',
        name: 'FlowTask',
        component: () => import('@/views/flow/TaskList.vue'),
        meta: { title: '待办任务', icon: 'List', group: '流程引擎', permission: 'flow:task:pending' }
      },
      {
        path: 'flow/category',
        name: 'FlowCategory',
        component: () => import('@/views/flow/CategoryList.vue'),
        meta: { title: '流程分类', icon: 'Folder', group: '流程引擎', permission: 'flow:definition:list' }
      },
      {
        path: 'flow/template',
        name: 'FlowTemplate',
        component: () => import('@/views/flow/TemplateList.vue'),
        meta: { title: '审批模板', icon: 'Document', group: '流程引擎', permission: 'flow:template:list' }
      },
      {
        path: 'flow/form',
        name: 'FlowForm',
        component: () => import('@/views/flow/FormList.vue'),
        meta: { title: '表单定义', icon: 'EditPen', group: '流程引擎', permission: 'flow:definition:list' }
      },
      {
        path: 'flow/group',
        name: 'FlowGroup',
        component: () => import('@/views/flow/GroupList.vue'),
        meta: { title: '候选组', icon: 'UserFilled', group: '流程引擎', permission: 'flow:candidate-group:list' }
      },
      {
        path: 'flow/log',
        name: 'FlowLog',
        component: () => import('@/views/flow/FlowLog.vue'),
        meta: { title: '操作日志', icon: 'DocumentChecked', group: '流程引擎', permission: 'flow:log:list' }
      },
      {
        path: 'flow/operation-history',
        name: 'FlowOperationHistory',
        component: () => import('@/views/flow/OperationHistory.vue'),
        meta: { title: '流程操作历史', icon: 'Clock', group: '流程引擎', permission: 'flow:log:list' }
      },
      {
        path: 'flow/modeler',
        name: 'BpmnModeler',
        component: () => import('@/views/flow/BpmnModeler.vue'),
        meta: { title: '流程建模', icon: 'MagicStick', group: '流程引擎', permission: 'flow:definition:list' }
      },
      {
        path: 'flow/jobs',
        name: 'FlowJobs',
        component: () => import('@/views/flow/Jobs.vue'),
        meta: { title: '作业管理', icon: 'Timer', group: '流程引擎', permission: 'flow:instance:list' }
      },
      {
        path: 'flow/statistics',
        name: 'FlowStatistics',
        component: () => import('@/views/flow/StatisticsDashboard.vue'),
        meta: { title: '流程统计', icon: 'DataAnalysis', group: '流程引擎', permission: 'flow:statistics:dashboard' }
      },
      {
        path: 'flow/version',
        name: 'FlowVersion',
        component: () => import('@/views/flow/VersionList.vue'),
        meta: { title: '版本管理', icon: 'Clock', group: '流程引擎', permission: 'flow:definition:list' }
      },
      {
        path: 'flow/notification',
        name: 'FlowNotification',
        component: () => import('@/views/flow/NotificationList.vue'),
        meta: { title: '通知中心', icon: 'Bell', group: '流程引擎', permission: 'flow:notification:manage' }
      },
      {
        path: 'flow/webhook',
        name: 'FlowWebhook',
        component: () => import('@/views/flow/WebhookList.vue'),
        meta: { title: 'Webhook', icon: 'Link', group: '流程引擎', permission: 'flow:webhook:list' }
      },
      {
        path: 'flow/sla',
        name: 'FlowSla',
        component: () => import('@/views/flow/SlaConfigList.vue'),
        meta: { title: 'SLA 时限', icon: 'Timer', group: '流程引擎', permission: 'flow:sla:list' }
      },
      {
        path: 'flow/escalation',
        name: 'FlowEscalation',
        component: () => import('@/views/flow/EscalationList.vue'),
        meta: { title: '任务升级', icon: 'TopRight', group: '流程引擎', permission: 'flow:escalation:list' }
      },
      {
        path: 'flow/migration',
        name: 'FlowMigration',
        component: () => import('@/views/flow/MigrationCenter.vue'),
        meta: { title: '迁移归档', icon: 'Switch', group: '流程引擎', permission: 'flow:migration:list' }
      },
      {
        path: 'flow/user-role',
        name: 'FlowUserRole',
        component: () => import('@/views/flow/UserRoleManage.vue'),
        meta: { title: '流程角色', icon: 'Avatar', group: '流程引擎', permission: 'flow:role:list' }
      },
      {
        path: 'flow/favorite',
        name: 'FlowFavorite',
        component: () => import('@/views/flow/FavoriteList.vue'),
        meta: { title: '流程收藏', icon: 'Star', group: '流程引擎', permission: 'flow:definition:list' }
      },
      {
        path: 'flow/consistency',
        name: 'FlowConsistency',
        component: () => import('@/views/flow/ConsistencyCheck.vue'),
        meta: { title: '一致性巡检', icon: 'CircleCheck', group: '流程引擎', permission: 'flow:consistency:check' }
      },



      {
        path: 'quartz/job',
        name: 'QuartzJob',
        component: () => import('@/views/quartz/JobList.vue'),
        meta: { title: '定时任务', icon: 'Timer', group: '调度中心', permission: 'quartz:job:list' }
      },
      {
        path: 'quartz/log',
        name: 'QuartzLog',
        component: () => import('@/views/quartz/ExecutionLog.vue'),
        meta: { title: '执行日志', icon: 'DocumentChecked', group: '调度中心', permission: 'quartz:log:list' }
      },
      {
        path: 'quartz/db-scheduler',
        name: 'DbSchedulerPanel',
        component: () => import('@/views/quartz/DbScheduler.vue'),
        // 与「执行日志」共用同一权限码，获得 quartz:log:list 即可访问面板
        meta: { title: '调度器面板', icon: 'Monitor', group: '调度中心', permission: 'quartz:log:list' }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('@/views/NotFound.vue'),
    meta: { public: true }
  }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes
})

router.beforeEach(async (to, from, next) => {
  const authStore = useAuthStore()

  if (to.meta.public) {
    next()
    return
  }
  if (!authStore.isLoggedIn) {
    next({ path: '/login', query: { redirect: to.fullPath } })
    return
  }

  // F9：roles/permissions 只存内存，刷新后丢失；有 token 但用户信息未装载时
  // 先恢复用户信息再放行，否则权限路由会被误判打回 dashboard。
  // 失败则清理登录态跳登录页；/login 为 public 路由不会再次进入本分支，无死循环风险
  if (!authStore.userInfoLoaded) {
    try {
      await authStore.fetchUserInfo()
    } catch (e) {
      authStore.clearAuth()
      next({ path: '/login', query: { redirect: to.fullPath } })
      return
    }
  }

  if (to.meta.permission && !authStore.hasPermission(to.meta.permission)) {
    next('/dashboard')
    return
  }

  const dictStore = useDictStore()
  if (Object.keys(dictStore.items).length === 0) {
    dictStore.loadAll().catch(() => {})
  }

  next()
})

export default router