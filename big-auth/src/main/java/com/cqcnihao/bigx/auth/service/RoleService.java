package com.cqcnihao.bigx.auth.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.auth.dto.RoleDTO;
import com.cqcnihao.bigx.auth.dto.RoleVO;

import java.util.List;

/**
 * 角色管理服务（对齐前端 api/role.js 契约）
 */
public interface RoleService {

    /** 分页查询（含 permIds 回显） */
    IPage<RoleVO> page(long current, long size);

    /** 启用角色列表（用户分配角色弹窗数据源） */
    List<RoleVO> listEnabled();

    RoleVO getById(Long id);

    /** 新增角色（roleCode 唯一） */
    RoleVO create(RoleDTO dto);

    /** 编辑角色（内置 admin 角色编码不可改） */
    RoleVO update(RoleDTO dto);

    /** 删除角色（内置角色不可删；级联清理角色-权限、用户-角色绑定） */
    void delete(Long id);

    /** 分配权限（全量覆盖；permIds 为 sys_permission.id 列表，落库转 perm_code） */
    void assignPerms(Long roleId, List<Long> permIds);
}
