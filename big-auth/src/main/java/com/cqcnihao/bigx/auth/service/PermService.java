package com.cqcnihao.bigx.auth.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.auth.dto.ConsistencyReportVO;
import com.cqcnihao.bigx.auth.dto.PermDTO;
import com.cqcnihao.bigx.auth.dto.PermVO;

import java.util.List;

/**
 * 权限管理服务（对齐前端 api/perm.js 契约）
 */
public interface PermService {

    /** 全量权限树（管理页与分配权限弹窗共用） */
    List<PermVO> tree();

    /** 分页查询（扁平列表） */
    IPage<PermVO> page(long current, long size);

    /** 新增权限（code 唯一；parentId 存在性校验） */
    PermVO create(PermDTO dto);

    /** 编辑权限（parentId 不可指向自身或后代，防环） */
    PermVO update(PermDTO dto);

    /** 删除权限（级联删除整棵子树 + 清理角色-权限绑定） */
    void delete(Long id);

    /** 一致性巡检：悬空 perms / 孤儿权限码 / 重复绑定 / 角色双轨不匹配 */
    ConsistencyReportVO consistency();
}
