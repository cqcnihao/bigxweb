package com.cqcnihao.bigx.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cqcnihao.bigx.auth.dto.DeptDTO;
import com.cqcnihao.bigx.auth.dto.DeptVO;
import com.cqcnihao.bigx.auth.entity.SysDept;
import com.cqcnihao.bigx.auth.entity.SysUser;
import com.cqcnihao.bigx.auth.mapper.SysDeptMapper;
import com.cqcnihao.bigx.auth.mapper.SysUserMapper;
import com.cqcnihao.bigx.auth.service.DeptService;
import com.cqcnihao.bigx.core.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeptServiceImpl implements DeptService {

    private static final String BUILTIN_ROOT_CODE = "ROOT";

    private final SysDeptMapper deptMapper;
    private final SysUserMapper userMapper;

    @Override
    public List<DeptVO> tree() {
        List<SysDept> all = deptMapper.selectList(new LambdaQueryWrapper<SysDept>()
                .orderByAsc(SysDept::getSort).orderByAsc(SysDept::getId));
        return buildTree(all);
    }

    @Override
    public List<DeptVO> listEnabled() {
        return deptMapper.selectList(new LambdaQueryWrapper<SysDept>()
                        .eq(SysDept::getStatus, 1)
                        .orderByAsc(SysDept::getSort))
                .stream().map(this::toVO).toList();
    }

    @Override
    public DeptVO getById(Long id) {
        SysDept dept = deptMapper.selectById(id);
        if (dept == null) {
            throw new BusinessException("404", "部门不存在");
        }
        return toVO(dept);
    }

    @Override
    public DeptVO create(DeptDTO dto) {
        checkDeptCodeUnique(dto.getDeptCode(), null);
        SysDept dept = new SysDept();
        applyDto(dept, dto);
        deptMapper.insert(dept);
        log.info("新增部门 {} ({})", dept.getDeptName(), dept.getDeptCode());
        return toVO(dept);
    }

    @Override
    public DeptVO update(DeptDTO dto) {
        if (dto.getDeptId() == null) {
            throw new BusinessException("400", "deptId 不能为空");
        }
        SysDept dept = deptMapper.selectById(dto.getDeptId());
        if (dept == null) {
            throw new BusinessException("404", "部门不存在");
        }
        checkDeptCodeUnique(dto.getDeptCode(), dto.getDeptId());
        applyDto(dept, dto);
        deptMapper.updateById(dept);
        log.info("编辑部门 {} ({})", dept.getDeptName(), dept.getDeptCode());
        return toVO(dept);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (id == null) {
            throw new BusinessException("400", "deptId 不能为空");
        }
        SysDept dept = deptMapper.selectById(id);
        if (dept == null) {
            throw new BusinessException("404", "部门不存在");
        }
        if (BUILTIN_ROOT_CODE.equals(dept.getDeptCode())) {
            throw new BusinessException("403", "内置根部门不允许删除");
        }
        Long childCount = deptMapper.selectCount(
                new LambdaQueryWrapper<SysDept>().eq(SysDept::getParentId, id));
        if (childCount != null && childCount > 0) {
            throw new BusinessException("400", "存在子部门，无法删除");
        }
        Long userCount = userMapper.selectCount(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getDeptId, id));
        if (userCount != null && userCount > 0) {
            throw new BusinessException("400", "部门下仍有用户，无法删除");
        }
        deptMapper.deleteById(id);
        log.info("删除部门 {} ({})", dept.getDeptName(), dept.getDeptCode());
    }

    private void applyDto(SysDept dept, DeptDTO dto) {
        dept.setParentId(dto.getParentId() == null ? 0L : dto.getParentId());
        dept.setDeptName(dto.getDeptName());
        dept.setDeptCode(dto.getDeptCode());
        dept.setLeader(dto.getLeader());
        dept.setPhone(dto.getPhone());
        dept.setEmail(dto.getEmail());
        dept.setSort(dto.getSort() == null ? 0 : dto.getSort());
        dept.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        dept.setDataScope(dto.getDataScope() == null ? 1 : dto.getDataScope());
    }

    private void checkDeptCodeUnique(String deptCode, Long excludeId) {
        if (!StringUtils.hasText(deptCode)) {
            return;
        }
        LambdaQueryWrapper<SysDept> wrapper = new LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getDeptCode, deptCode);
        if (excludeId != null) {
            wrapper.ne(SysDept::getId, excludeId);
        }
        Long count = deptMapper.selectCount(wrapper);
        if (count != null && count > 0) {
            throw new BusinessException("400", "部门编码已存在");
        }
    }

    private DeptVO toVO(SysDept dept) {
        DeptVO vo = new DeptVO();
        vo.setDeptId(dept.getId());
        vo.setParentId(dept.getParentId());
        vo.setDeptName(dept.getDeptName());
        vo.setDeptCode(dept.getDeptCode());
        vo.setLeader(dept.getLeader());
        vo.setPhone(dept.getPhone());
        vo.setEmail(dept.getEmail());
        vo.setSort(dept.getSort());
        vo.setStatus(dept.getStatus());
        vo.setDataScope(dept.getDataScope());
        vo.setCreateTime(dept.getCreateTime());
        return vo;
    }

    private List<DeptVO> buildTree(List<SysDept> all) {
        Map<Long, DeptVO> voMap = new HashMap<>();
        for (SysDept d : all) {
            voMap.put(d.getId(), toVO(d));
        }
        Map<Long, List<DeptVO>> childrenByParent = new HashMap<>();
        for (SysDept d : all) {
            childrenByParent.computeIfAbsent(d.getParentId(), k -> new ArrayList<>())
                    .add(voMap.get(d.getId()));
        }
        for (DeptVO vo : voMap.values()) {
            vo.setChildren(childrenByParent.getOrDefault(vo.getDeptId(), new ArrayList<>()));
        }
        return childrenByParent.getOrDefault(0L, new ArrayList<>());
    }
}