package com.cqcnihao.bigx.auth.service;

import com.cqcnihao.bigx.auth.dto.PostDTO;
import com.cqcnihao.bigx.auth.dto.PostVO;

import java.util.List;

/**
 * 岗位管理服务（行政岗位维度，与角色/部门正交）
 */
public interface PostService {

    /** 全量列表（管理页展示 + 用户分配岗位弹窗数据源，均按 sort 升序） */
    List<PostVO> list();

    /** 新增岗位（postCode 唯一） */
    PostVO create(PostDTO dto);

    /** 编辑岗位（postCode 创建后不可修改） */
    PostVO update(PostDTO dto);

    /** 删除岗位（有关联用户时禁止删除） */
    void delete(Long postId);
}
