package com.cqcnihao.bigx.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cqcnihao.bigx.auth.dto.ConsistencyReportVO;
import com.cqcnihao.bigx.auth.dto.PermDTO;
import com.cqcnihao.bigx.auth.dto.PermVO;
import com.cqcnihao.bigx.auth.entity.SysMenu;
import com.cqcnihao.bigx.auth.entity.SysPermission;
import com.cqcnihao.bigx.auth.entity.SysRoleMenu;
import com.cqcnihao.bigx.auth.entity.SysRolePermission;
import com.cqcnihao.bigx.auth.mapper.SysMenuMapper;
import com.cqcnihao.bigx.auth.mapper.SysPermissionMapper;
import com.cqcnihao.bigx.auth.mapper.SysRoleMenuMapper;
import com.cqcnihao.bigx.auth.mapper.SysRolePermissionMapper;
import com.cqcnihao.bigx.auth.service.PermService;
import com.cqcnihao.bigx.core.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 权限管理实现：前端 name/code/type 映射实体 perm_name/perm_code/resource_type；
 * 树与子树收集均内存全量加载组装（表几十行，无递归 SQL 必要）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PermServiceImpl implements PermService {

    private final SysPermissionMapper permissionMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final SysMenuMapper menuMapper;
    private final SysRoleMenuMapper roleMenuMapper;

    /** 通配符权限码（admin 专属），不参与菜单关联与孤儿判定 */
    private static final String WILDCARD_CODE = "*";

    /**
     * 孤儿豁免清单：登录会话/平台级 API 权限码，无菜单入口属正常设计，巡检不报孤儿。
     * （auth:kickout 已实现踢人下线并绑定菜单按钮，不再豁免）
     */
    private static final Set<String> ORPHAN_EXEMPT_CODES = Set.of(
            "auth:login", "auth:logout", "auth:register", "auth:userinfo",
            "auth:password:change", "auth:tenant:list");

    @Override
    public List<PermVO> tree() {
        List<SysPermission> all = permissionMapper.selectList(
                new LambdaQueryWrapper<SysPermission>().orderByAsc(SysPermission::getSort));
        Map<String, List<String>> menuRefs = loadMenuRefsByPermCode();
        Map<Long, PermVO> nodeMap = new HashMap<>();
        for (SysPermission p : all) {
            PermVO vo = toVO(p);
            vo.setMenuRefs(menuRefs.getOrDefault(p.getPermCode(), List.of()));
            nodeMap.put(p.getId(), vo);
        }
        List<PermVO> roots = new ArrayList<>();
        for (SysPermission p : all) {
            PermVO node = nodeMap.get(p.getId());
            PermVO parent = p.getParentId() == null ? null : nodeMap.get(p.getParentId());
            if (parent == null || parent.getId().equals(node.getId())) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }
    @Override
    public IPage<PermVO> page(long current, long size) {
        Page<SysPermission> page = permissionMapper.selectPage(new Page<>(current, size),
                new LambdaQueryWrapper<SysPermission>()
                        .orderByAsc(SysPermission::getModule)
                        .orderByAsc(SysPermission::getSort));
        Map<String, List<String>> menuRefs = loadMenuRefsByPermCode();
        Page<PermVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(page.getRecords().stream().map(p -> {
            PermVO vo = toVO(p);
            vo.setMenuRefs(menuRefs.getOrDefault(p.getPermCode(), List.of()));
            return vo;
        }).toList());
        return result;
    }

    @Override
    public PermVO create(PermDTO dto) {
        checkCodeUnique(dto.getCode(), null);
        checkParentExists(dto.getParentId());
        SysPermission perm = new SysPermission();
        applyDto(perm, dto);
        permissionMapper.insert(perm);
        log.info("新增权限 {} ({})", dto.getName(), dto.getCode());
        return toVO(perm);
    }

    @Override
    public PermVO update(PermDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException("400", "id 不能为空");
        }
        SysPermission perm = permissionMapper.selectById(dto.getId());
        if (perm == null) {
            throw new BusinessException("404", "权限不存在");
        }
        checkCodeUnique(dto.getCode(), dto.getId());
        if (dto.getParentId() != null && !dto.getParentId().equals(perm.getParentId())) {
            checkParentExists(dto.getParentId());
            // 防环：parentId 不可指向自身或自己的后代
            if (dto.getParentId().equals(perm.getId())
                    || collectSubtreeIds(perm.getId()).contains(dto.getParentId())) {
                throw new BusinessException("400", "上级权限不能是自身或其子节点");
            }
        }
        applyDto(perm, dto);
        permissionMapper.updateById(perm);
        log.info("编辑权限 {} ({})", perm.getPermName(), perm.getPermCode());
        return toVO(perm);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (id == null) {
            throw new BusinessException("400", "id 不能为空");
        }
        if (permissionMapper.selectById(id) == null) {
            throw new BusinessException("404", "权限不存在");
        }
        // 级联：整棵子树（含自身），并清理角色-权限绑定
        Set<Long> subtreeIds = collectSubtreeIds(id);
        List<String> codes = permissionMapper.selectList(new LambdaQueryWrapper<SysPermission>()
                        .in(SysPermission::getId, subtreeIds))
                .stream().map(SysPermission::getPermCode).toList();
        permissionMapper.deleteBatchIds(subtreeIds);
        if (!codes.isEmpty()) {
            rolePermissionMapper.delete(new LambdaQueryWrapper<SysRolePermission>()
                    .in(SysRolePermission::getPermCode, codes));
        }
        log.info("删除权限子树 ids={} codes={}", subtreeIds, codes);
    }

    @Override
    public ConsistencyReportVO consistency() {
        ConsistencyReportVO report = new ConsistencyReportVO();
        List<SysPermission> allPerms = permissionMapper.selectList(null);
        List<SysMenu> allMenus = menuMapper.selectList(null);
        Set<String> permCodes = allPerms.stream().map(SysPermission::getPermCode).collect(java.util.stream.Collectors.toSet());

        // 1. 悬空 perms：菜单绑定的权限码不存在
        Map<String, List<String>> menuRefsByCode = new HashMap<>();
        for (SysMenu m : allMenus) {
            if (StringUtils.hasText(m.getPerms())) {
                menuRefsByCode.computeIfAbsent(m.getPerms(), k -> new ArrayList<>())
                        .add(m.getId() + ":" + m.getMenuName());
                if (!permCodes.contains(m.getPerms())) {
                    ConsistencyReportVO.DanglingPerm item = new ConsistencyReportVO.DanglingPerm();
                    item.setMenuId(m.getId());
                    item.setMenuName(m.getMenuName());
                    item.setPerms(m.getPerms());
                    report.getDanglingPerms().add(item);
                }
            }
        }

        // 2. 孤儿权限码：无任何菜单引用（排除通配符与登录会话类豁免码）
        for (SysPermission p : allPerms) {
            if (!WILDCARD_CODE.equals(p.getPermCode())
                    && !ORPHAN_EXEMPT_CODES.contains(p.getPermCode())
                    && !menuRefsByCode.containsKey(p.getPermCode())) {
                ConsistencyReportVO.OrphanCode item = new ConsistencyReportVO.OrphanCode();
                item.setPermCode(p.getPermCode());
                item.setPermName(p.getPermName());
                report.getOrphanCodes().add(item);
            }
        }

        // 3. 重复绑定：同一权限码被多个【按钮节点】绑定（页面节点复用同一码作门槛属合理，不报）
        Map<String, List<String>> btnRefsByCode = new HashMap<>();
        for (SysMenu m : allMenus) {
            if (StringUtils.hasText(m.getPerms()) && Integer.valueOf(3).equals(m.getMenuType())) {
                btnRefsByCode.computeIfAbsent(m.getPerms(), k -> new ArrayList<>())
                        .add(m.getId() + ":" + m.getMenuName());
            }
        }
        for (Map.Entry<String, List<String>> entry : btnRefsByCode.entrySet()) {
            if (entry.getValue().size() > 1) {
                ConsistencyReportVO.DuplicateBinding item = new ConsistencyReportVO.DuplicateBinding();
                item.setPerms(entry.getKey());
                item.setMenuRefs(entry.getValue());
                report.getDuplicateBindings().add(item);
            }
        }

        // 4. 角色双轨不匹配：sys_role_menu 与 sys_role_permission 对照
        List<SysRoleMenu> roleMenus = roleMenuMapper.selectList(null);
        List<SysRolePermission> rolePerms = rolePermissionMapper.selectList(null);
        Map<Long, String> menuPermById = allMenus.stream()
                .filter(m -> StringUtils.hasText(m.getPerms()))
                .collect(java.util.stream.Collectors.toMap(SysMenu::getId, SysMenu::getPerms, (a, b) -> a));
        Map<String, Set<String>> expectedByRole = new HashMap<>();
        for (SysRoleMenu rm : roleMenus) {
            String perm = menuPermById.get(rm.getMenuId());
            if (perm != null) {
                expectedByRole.computeIfAbsent(rm.getRoleCode(), k -> new HashSet<>()).add(perm);
            }
        }
        Map<String, Set<String>> actualByRole = new HashMap<>();
        for (SysRolePermission rp : rolePerms) {
            actualByRole.computeIfAbsent(rp.getRoleCode(), k -> new HashSet<>()).add(rp.getPermCode());
        }
        Set<String> allRoles = new HashSet<>();
        allRoles.addAll(expectedByRole.keySet());
        allRoles.addAll(actualByRole.keySet());
        for (String role : allRoles) {
            Set<String> expected = expectedByRole.getOrDefault(role, Set.of());
            Set<String> actual = actualByRole.getOrDefault(role, Set.of());
            Set<String> missing = new HashSet<>(expected);
            missing.removeAll(actual);
            if (!missing.isEmpty()) {
                ConsistencyReportVO.RoleMismatch item = new ConsistencyReportVO.RoleMismatch();
                item.setRoleCode(role);
                item.setType("MENU_WITHOUT_PERM");
                item.setDetail("已分配菜单但缺权限码: " + String.join(", ", missing));
                report.getRoleMismatches().add(item);
            }
            // 有权限码但对应菜单未分配（仅限被菜单绑定的码；纯 API 码不报）
            Set<String> extra = new HashSet<>(actual);
            extra.removeAll(expected);
            extra.retainAll(menuRefsByCode.keySet());
            if (!extra.isEmpty()) {
                ConsistencyReportVO.RoleMismatch item = new ConsistencyReportVO.RoleMismatch();
                item.setRoleCode(role);
                item.setType("PERM_WITHOUT_MENU");
                item.setDetail("已授权权限码但对应菜单未分配: " + String.join(", ", extra));
                report.getRoleMismatches().add(item);
            }
        }
        log.info("权限一致性巡检: 悬空={} 孤儿={} 重复绑定={} 角色不匹配={}",
                report.getDanglingPerms().size(), report.getOrphanCodes().size(),
                report.getDuplicateBindings().size(), report.getRoleMismatches().size());
        return report;
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    /** 权限码 → 引用它的菜单节点列表（"id:名称"），供强关联展示与巡检共用 */
    private Map<String, List<String>> loadMenuRefsByPermCode() {
        Map<String, List<String>> result = new HashMap<>();
        for (SysMenu m : menuMapper.selectList(new LambdaQueryWrapper<SysMenu>().isNotNull(SysMenu::getPerms))) {
            if (StringUtils.hasText(m.getPerms())) {
                result.computeIfAbsent(m.getPerms(), k -> new ArrayList<>())
                        .add(m.getId() + ":" + m.getMenuName());
            }
        }
        return result;
    }

    /** 迭代式收集子树 ID（含自身）；全量建 parent→children 索引，避免递归查库 */
    private Set<Long> collectSubtreeIds(Long rootId) {
        List<SysPermission> all = permissionMapper.selectList(null);
        Map<Long, List<Long>> childrenIndex = new HashMap<>();
        for (SysPermission p : all) {
            if (p.getParentId() != null) {
                childrenIndex.computeIfAbsent(p.getParentId(), k -> new ArrayList<>()).add(p.getId());
            }
        }
        Set<Long> result = new HashSet<>();
        Deque<Long> stack = new ArrayDeque<>();
        stack.push(rootId);
        while (!stack.isEmpty()) {
            Long current = stack.pop();
            if (!result.add(current)) {
                continue;
            }
            List<Long> children = childrenIndex.get(current);
            if (children != null) {
                for (Long child : children) {
                    if (!child.equals(current)) {
                        stack.push(child);
                    }
                }
            }
        }
        return result;
    }

    private void checkCodeUnique(String code, Long excludeId) {
        if (!StringUtils.hasText(code)) {
            return;
        }
        LambdaQueryWrapper<SysPermission> wrapper = new LambdaQueryWrapper<SysPermission>()
                .eq(SysPermission::getPermCode, code);
        if (excludeId != null) {
            wrapper.ne(SysPermission::getId, excludeId);
        }
        Long count = permissionMapper.selectCount(wrapper);
        if (count != null && count > 0) {
            throw new BusinessException("400", "权限码已存在");
        }
    }

    private void checkParentExists(Long parentId) {
        if (parentId == null || parentId == 0L) {
            return;
        }
        if (permissionMapper.selectById(parentId) == null) {
            throw new BusinessException("400", "上级权限不存在");
        }
    }

    private void applyDto(SysPermission perm, PermDTO dto) {
        perm.setPermCode(dto.getCode());
        perm.setPermName(dto.getName());
        perm.setResourceType(dto.getType());
        perm.setParentId(dto.getParentId() == null ? 0L : dto.getParentId());
        perm.setSort(dto.getSort() == null ? 0 : dto.getSort());
    }

    private PermVO toVO(SysPermission p) {
        PermVO vo = new PermVO();
        vo.setId(p.getId());
        vo.setParentId(p.getParentId());
        vo.setName(p.getPermName());
        vo.setCode(p.getPermCode());
        vo.setType(p.getResourceType());
        vo.setSort(p.getSort());
        return vo;
    }
}