package com.cqcnihao.bigx.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cqcnihao.bigx.auth.dto.MenuDTO;
import com.cqcnihao.bigx.auth.dto.MenuVO;
import com.cqcnihao.bigx.auth.entity.SysMenu;
import com.cqcnihao.bigx.auth.entity.SysPermission;
import com.cqcnihao.bigx.auth.entity.SysRole;
import com.cqcnihao.bigx.auth.entity.SysRoleMenu;
import com.cqcnihao.bigx.auth.mapper.SysMenuMapper;
import com.cqcnihao.bigx.auth.mapper.SysPermissionMapper;
import com.cqcnihao.bigx.auth.mapper.SysRoleMapper;
import com.cqcnihao.bigx.auth.mapper.SysRoleMenuMapper;
import com.cqcnihao.bigx.auth.service.MenuService;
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
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * 菜单管理实现：前端 title/permission/type 映射实体 menu_name/perms/menu_type；
 * menu_code 由后端生成（path 派生或 UUID 短码，满足唯一键）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MenuServiceImpl implements MenuService {

    private final SysMenuMapper menuMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SysRoleMapper roleMapper;
    private final SysPermissionMapper permissionMapper;

    @Override
    public List<MenuVO> tree() {
        List<SysMenu> all = menuMapper.selectList(
                new LambdaQueryWrapper<SysMenu>().orderByAsc(SysMenu::getSort));
        Map<Long, MenuVO> nodeMap = new HashMap<>();
        for (SysMenu m : all) {
            nodeMap.put(m.getId(), toVO(m));
        }
        List<MenuVO> roots = new ArrayList<>();
        for (SysMenu m : all) {
            MenuVO node = nodeMap.get(m.getId());
            MenuVO parent = m.getParentId() == null ? null : nodeMap.get(m.getParentId());
            if (parent == null || parent.getId().equals(node.getId())) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    @Override
    public List<MenuVO> list() {
        return menuMapper.selectList(new LambdaQueryWrapper<SysMenu>().orderByAsc(SysMenu::getSort))
                .stream().map(this::toVO).toList();
    }

    @Override
    public MenuVO create(MenuDTO dto) {
        checkParentExists(dto.getParentId());
        SysMenu menu = new SysMenu();
        applyDto(menu, dto);
        checkPermsBinding(menu, null);
        // menuCode 未填写时由后端生成，避免唯一键冲突
        if (!StringUtils.hasText(menu.getMenuCode())) {
            menu.setMenuCode(generateMenuCode(dto));
        }
        menuMapper.insert(menu);
        log.info("新增菜单 {} (id={})", menu.getMenuName(), menu.getId());
        return toVO(menu);
    }

    @Override
    public MenuVO update(MenuDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException("400", "id 不能为空");
        }
        SysMenu menu = menuMapper.selectById(dto.getId());
        if (menu == null) {
            throw new BusinessException("404", "菜单不存在");
        }
        if (dto.getParentId() != null && !dto.getParentId().equals(menu.getParentId())) {
            checkParentExists(dto.getParentId());
            // 防环：parentId 不可指向自身或自己的后代
            if (dto.getParentId().equals(menu.getId())
                    || collectSubtreeIds(menu.getId()).contains(dto.getParentId())) {
                throw new BusinessException("400", "上级菜单不能是自身或其子节点");
            }
        }
        applyDto(menu, dto);
        checkPermsBinding(menu, menu.getId());
        menuMapper.updateById(menu);
        log.info("编辑菜单 {} (id={})", menu.getMenuName(), menu.getId());
        return toVO(menu);
    }
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (id == null) {
            throw new BusinessException("400", "id 不能为空");
        }
        if (menuMapper.selectById(id) == null) {
            throw new BusinessException("404", "菜单不存在");
        }
        // 级联：整棵子树（含自身），并清理角色-菜单绑定
        Set<Long> subtreeIds = collectSubtreeIds(id);
        menuMapper.deleteBatchIds(subtreeIds);
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().in(SysRoleMenu::getMenuId, subtreeIds));
        log.info("删除菜单子树 ids={}", subtreeIds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignMenus(Long roleId, List<Long> menuIds) {
        if (roleId == null) {
            throw new BusinessException("400", "roleId 不能为空");
        }
        // roleId 为 sys_role.id，需先解析为 roleCode（sys_role_menu 以 role_code 关联）
        String roleCode = resolveRoleCode(roleId);
        Set<Long> wantedIds = menuIds == null ? Set.of()
                : new HashSet<>(menuIds.stream().filter(Objects::nonNull).toList());
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleCode, roleCode));
        for (Long menuId : wantedIds) {
            SysRoleMenu rm = new SysRoleMenu();
            rm.setRoleCode(roleCode);
            rm.setMenuId(menuId);
            roleMenuMapper.insert(rm);
        }
        log.info("角色 {} 分配菜单 {} 项", roleCode, wantedIds.size());
    }

    @Override
    public List<Long> getAssignedMenuIds(Long roleId) {
        if (roleId == null) {
            throw new BusinessException("400", "roleId 不能为空");
        }
        String roleCode = resolveRoleCode(roleId);
        return roleMenuMapper.selectList(
                new LambdaQueryWrapper<SysRoleMenu>()
                        .select(SysRoleMenu::getMenuId)
                        .eq(SysRoleMenu::getRoleCode, roleCode))
                .stream().map(SysRoleMenu::getMenuId).toList();
    }

    /** 根据 sys_role.id 解析 role_code */
    private String resolveRoleCode(Long roleId) {
        SysRole role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BusinessException("404", "角色不存在");
        }
        return role.getRoleCode();
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    /** 迭代式收集子树 ID（含自身）；全量建 parent→children 索引，避免递归查库 */
    private Set<Long> collectSubtreeIds(Long rootId) {
        List<SysMenu> all = menuMapper.selectList(null);
        Map<Long, List<Long>> childrenIndex = new HashMap<>();
        for (SysMenu m : all) {
            if (m.getParentId() != null) {
                childrenIndex.computeIfAbsent(m.getParentId(), k -> new ArrayList<>()).add(m.getId());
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

    private void checkParentExists(Long parentId) {
        if (parentId == null || parentId == 0L) {
            return;
        }
        if (menuMapper.selectById(parentId) == null) {
            throw new BusinessException("400", "上级菜单不存在");
        }
    }

    /**
     * 强关联校验：菜单绑定权限码（perms）时，权限码必须已存在于 sys_permission。
     * 重复绑定不在此拦截（同一动作多个 UI 入口共用一码属合理复用），由一致性巡检报告供人工甄别。
     */
    private void checkPermsBinding(SysMenu menu, Long selfId) {
        if (!StringUtils.hasText(menu.getPerms())) {
            return;
        }
        String code = menu.getPerms().trim();
        menu.setPerms(code);
        SysPermission perm = permissionMapper.selectOne(
                new LambdaQueryWrapper<SysPermission>().eq(SysPermission::getPermCode, code));
        if (perm == null) {
            throw new BusinessException("400", "绑定权限码不存在: " + code + "，请先在权限码管理中创建");
        }
    }

    /** menu_code 唯一键生成：优先取路由路径派生（/auth/user → auth-user），否则 UUID 短码 */
    private String generateMenuCode(MenuDTO dto) {
        if (StringUtils.hasText(dto.getPath())) {
            return dto.getPath().replace('/', '-').replaceAll("^-+", "");
        }
        return "menu-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private void applyDto(SysMenu menu, MenuDTO dto) {
        menu.setParentId(dto.getParentId() == null ? 0L : dto.getParentId());
        menu.setMenuName(dto.getTitle());
        menu.setPath(dto.getPath());
        menu.setComponent(dto.getComponent());
        menu.setIcon(dto.getIcon());
        menu.setPerms(dto.getPermission());
        menu.setMenuType(dto.getType() == null ? 2 : dto.getType());
        menu.setSort(dto.getSort() == null ? 0 : dto.getSort());
        menu.setVisible(dto.getVisible() == null ? 1 : dto.getVisible());
        menu.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        // menuCode 留空时保留原值/由 create 自动生成；编辑时允许显式修改
        if (StringUtils.hasText(dto.getMenuCode())) {
            menu.setMenuCode(dto.getMenuCode().trim());
        }
    }

    private MenuVO toVO(SysMenu m) {
        MenuVO vo = new MenuVO();
        vo.setId(m.getId());
        vo.setParentId(m.getParentId());
        vo.setTitle(m.getMenuName());
        vo.setMenuCode(m.getMenuCode());
        vo.setPath(m.getPath());
        vo.setComponent(m.getComponent());
        vo.setIcon(m.getIcon());
        vo.setPermission(m.getPerms());
        vo.setType(m.getMenuType());
        vo.setSort(m.getSort());
        vo.setVisible(m.getVisible());
        vo.setStatus(m.getStatus());
        return vo;
    }
}