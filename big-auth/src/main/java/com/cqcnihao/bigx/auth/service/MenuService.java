package com.cqcnihao.bigx.auth.service;

import com.cqcnihao.bigx.auth.dto.MenuDTO;
import com.cqcnihao.bigx.auth.dto.MenuVO;

import java.util.List;

/**
 * 菜单管理服务（对齐前端 api/menu.js 契约）
 */
public interface MenuService {

    /** 全量菜单树 */
    List<MenuVO> tree();

    /** 全量菜单扁平列表 */
    List<MenuVO> list();

    /** 新增菜单（menuCode 自动生成） */
    MenuVO create(MenuDTO dto);

    /** 编辑菜单（parentId 不可指向自身或后代，防环） */
    MenuVO update(MenuDTO dto);

    /** 删除菜单（级联删除整棵子树 + 清理角色-菜单绑定） */
    void delete(Long id);

    /** 角色分配菜单（全量覆盖；roleId 为 sys_role.id；menuIds 为 sys_menu.id 列表） */
    void assignMenus(Long roleId, List<Long> menuIds);

    /** 查询角色已分配的菜单 ID 列表 */
    List<Long> getAssignedMenuIds(Long roleId);
}