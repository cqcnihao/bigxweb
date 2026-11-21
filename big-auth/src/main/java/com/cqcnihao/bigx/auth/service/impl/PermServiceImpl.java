package com.cqcnihao.bigx.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cqcnihao.bigx.auth.dto.PermDTO;
import com.cqcnihao.bigx.auth.dto.PermVO;
import com.cqcnihao.bigx.auth.entity.SysPermission;
import com.cqcnihao.bigx.auth.entity.SysRolePermission;
import com.cqcnihao.bigx.auth.mapper.SysPermissionMapper;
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

    @Override
    public List<PermVO> tree() {
        List<SysPermission> all = permissionMapper.selectList(
                new LambdaQueryWrapper<SysPermission>().orderByAsc(SysPermission::getSort));
        Map<Long, PermVO> nodeMap = new HashMap<>();
        for (SysPermission p : all) {
            nodeMap.put(p.getId(), toVO(p));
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
        Page<PermVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(page.getRecords().stream().map(this::toVO).toList());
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
    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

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