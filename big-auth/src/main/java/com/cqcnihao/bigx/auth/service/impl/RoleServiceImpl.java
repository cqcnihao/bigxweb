package com.cqcnihao.bigx.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cqcnihao.bigx.auth.dto.RoleDTO;
import com.cqcnihao.bigx.auth.dto.RoleVO;
import com.cqcnihao.bigx.auth.entity.SysPermission;
import com.cqcnihao.bigx.auth.entity.SysRole;
import com.cqcnihao.bigx.auth.entity.SysRolePermission;
import com.cqcnihao.bigx.auth.entity.SysUserRole;
import com.cqcnihao.bigx.auth.mapper.SysPermissionMapper;
import com.cqcnihao.bigx.auth.mapper.SysRoleMapper;
import com.cqcnihao.bigx.auth.mapper.SysRolePermissionMapper;
import com.cqcnihao.bigx.auth.mapper.SysUserRoleMapper;
import com.cqcnihao.bigx.auth.service.RoleService;
import com.cqcnihao.bigx.core.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 角色管理实现。
 * <p>
 * 关键约束（真实库结构决定）：
 * <ul>
 *   <li>sys_role_permission 以 perm_code 关联（无 perm_id 列），前端分配权限树提交 permIds，
 *       落库前做 sys_permission.id → perm_code 映射，回显时反向映射；</li>
 *   <li>内置角色 admin/manager/user 不可删除，admin 角色编码与权限绑定不可修改；</li>
 *   <li>备注字段：前端 remark ↔ 实体 description 列。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements RoleService {

    /** 内置角色编码（不可删除） */
    private static final Set<String> BUILTIN_ROLE_CODES = Set.of("admin", "manager", "user");

    private final SysRoleMapper roleMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysPermissionMapper permissionMapper;

    @Override
    public IPage<RoleVO> page(long current, long size) {
        Page<SysRole> page = roleMapper.selectPage(new Page<>(current, size),
                new LambdaQueryWrapper<SysRole>().orderByAsc(SysRole::getId));
        List<RoleVO> vos = page.getRecords().stream().map(this::toVO).toList();
        Map<String, List<Long>> permMap = loadPermIdsByRoleCodes(
                vos.stream().map(RoleVO::getRoleCode).toList());
        vos.forEach(vo -> vo.setPermIds(permMap.getOrDefault(vo.getRoleCode(), List.of())));
        Page<RoleVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(vos);
        return result;
    }

    @Override
    public List<RoleVO> listEnabled() {
        return roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                        .eq(SysRole::getStatus, 1)
                        .orderByAsc(SysRole::getSort))
                .stream().map(this::toVO).toList();
    }

    @Override
    public RoleVO getById(Long id) {
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException("404", "角色不存在");
        }
        RoleVO vo = toVO(role);
        vo.setPermIds(loadPermIdsByRoleCodes(List.of(role.getRoleCode()))
                .getOrDefault(role.getRoleCode(), List.of()));
        return vo;
    }

    @Override
    public RoleVO create(RoleDTO dto) {
        checkRoleCodeUnique(dto.getRoleCode(), null);
        SysRole role = new SysRole();
        applyDto(role, dto);
        roleMapper.insert(role);
        log.info("新增角色 {} ({})", role.getRoleName(), role.getRoleCode());
        return toVO(role);
    }

    @Override
    public RoleVO update(RoleDTO dto) {
        if (dto.getRoleId() == null) {
            throw new BusinessException("400", "roleId 不能为空");
        }
        SysRole role = roleMapper.selectById(dto.getRoleId());
        if (role == null) {
            throw new BusinessException("404", "角色不存在");
        }
        // 内置 admin 角色的编码是所有权限/用户绑定的锚点，改码会导致绑定失效，禁止修改
        if ("admin".equals(role.getRoleCode()) && !dto.getRoleCode().equals(role.getRoleCode())) {
            throw new BusinessException("403", "内置管理员角色的编码不允许修改");
        }
        checkRoleCodeUnique(dto.getRoleCode(), dto.getRoleId());
        applyDto(role, dto);
        roleMapper.updateById(role);
        log.info("编辑角色 {} ({})", role.getRoleName(), role.getRoleCode());
        return toVO(role);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (id == null) {
            throw new BusinessException("400", "roleId 不能为空");
        }
        SysRole role = roleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException("404", "角色不存在");
        }
        if (BUILTIN_ROLE_CODES.contains(role.getRoleCode())) {
            throw new BusinessException("403", "内置角色不允许删除");
        }
        roleMapper.deleteById(id);
        rolePermissionMapper.delete(new LambdaQueryWrapper<SysRolePermission>()
                .eq(SysRolePermission::getRoleCode, role.getRoleCode()));
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getRoleCode, role.getRoleCode()));
        log.info("删除角色 {} ({})", role.getRoleName(), role.getRoleCode());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignPerms(Long roleId, List<Long> permIds) {
        if (roleId == null) {
            throw new BusinessException("400", "roleId 不能为空");
        }
        SysRole role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BusinessException("404", "角色不存在");
        }
        // 内置 admin 全量绑定来自种子数据，被覆盖后会导致系统失去管理员，禁止修改
        if ("admin".equals(role.getRoleCode())) {
            throw new BusinessException("403", "内置管理员角色的权限不允许修改");
        }
        Set<Long> wantedIds = permIds == null ? Set.of()
                : new HashSet<>(permIds.stream().filter(Objects::nonNull).toList());
        List<SysPermission> perms = wantedIds.isEmpty() ? List.of()
                : permissionMapper.selectList(new LambdaQueryWrapper<SysPermission>()
                        .in(SysPermission::getId, wantedIds));
        if (perms.size() != wantedIds.size()) {
            throw new BusinessException("400", "包含不存在的权限");
        }
        Set<String> permCodes = perms.stream()
                .map(SysPermission::getPermCode).collect(Collectors.toSet());
        // 全量覆盖式分配
        rolePermissionMapper.delete(new LambdaQueryWrapper<SysRolePermission>()
                .eq(SysRolePermission::getRoleCode, role.getRoleCode()));
        for (String permCode : permCodes) {
            SysRolePermission rp = new SysRolePermission();
            rp.setRoleCode(role.getRoleCode());
            rp.setPermCode(permCode);
            rolePermissionMapper.insert(rp);
        }
        log.info("角色 {} ({}) 分配权限 {} 项", role.getRoleName(), role.getRoleCode(), permCodes.size());
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    private void applyDto(SysRole role, RoleDTO dto) {
        role.setRoleCode(dto.getRoleCode());
        role.setRoleName(dto.getRoleName());
        role.setSort(dto.getSort() == null ? 0 : dto.getSort());
        role.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        // 数据权限：1-全部 2-本部门及以下 3-仅本部门 4-仅本人（非法值归位"全部"）
        Integer ds = dto.getDataScope();
        role.setDataScope(ds == null || ds < 1 || ds > 4 ? 1 : ds);
        // 前端 remark ↔ 实体 description 列
        role.setDescription(dto.getRemark());
    }

    private void checkRoleCodeUnique(String roleCode, Long excludeId) {
        if (!StringUtils.hasText(roleCode)) {
            return;
        }
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getRoleCode, roleCode);
        if (excludeId != null) {
            wrapper.ne(SysRole::getId, excludeId);
        }
        Long count = roleMapper.selectCount(wrapper);
        if (count != null && count > 0) {
            throw new BusinessException("400", "角色编码已存在");
        }
    }

    private RoleVO toVO(SysRole role) {
        RoleVO vo = new RoleVO();
        vo.setRoleId(role.getId());
        vo.setRoleName(role.getRoleName());
        vo.setRoleCode(role.getRoleCode());
        vo.setSort(role.getSort());
        vo.setRemark(role.getDescription());
        vo.setStatus(role.getStatus());
        vo.setDataScope(role.getDataScope());
        vo.setCreateTime(role.getCreateTime());
        return vo;
    }

    /**
     * 批量回填 permIds：sys_role_permission.perm_code → sys_permission.id 反向映射。
     * 权限表体量小（几十行），直接全量加载构建 code→id 字典。
     */
    private Map<String, List<Long>> loadPermIdsByRoleCodes(List<String> roleCodes) {
        if (roleCodes.isEmpty()) {
            return Map.of();
        }
        List<SysRolePermission> links = rolePermissionMapper.selectList(
                new LambdaQueryWrapper<SysRolePermission>().in(SysRolePermission::getRoleCode, roleCodes));
        if (links.isEmpty()) {
            return Map.of();
        }
        Map<String, Long> codeToId = permissionMapper.selectList(null).stream()
                .collect(Collectors.toMap(SysPermission::getPermCode, SysPermission::getId, (a, b) -> a));
        Map<String, List<Long>> result = new HashMap<>();
        for (SysRolePermission link : links) {
            Long permId = codeToId.get(link.getPermCode());
            if (permId != null) {
                result.computeIfAbsent(link.getRoleCode(), k -> new java.util.ArrayList<>()).add(permId);
            }
        }
        return result;
    }
}
