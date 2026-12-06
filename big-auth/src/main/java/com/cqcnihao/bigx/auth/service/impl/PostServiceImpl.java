package com.cqcnihao.bigx.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cqcnihao.bigx.auth.dto.PostDTO;
import com.cqcnihao.bigx.auth.dto.PostVO;
import com.cqcnihao.bigx.auth.entity.SysPost;
import com.cqcnihao.bigx.auth.entity.SysUserPost;
import com.cqcnihao.bigx.auth.mapper.SysPostMapper;
import com.cqcnihao.bigx.auth.mapper.SysUserPostMapper;
import com.cqcnihao.bigx.auth.service.PostService;
import com.cqcnihao.bigx.core.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 岗位管理实现。
 * <ul>
 *   <li>postCode 唯一且创建后不可修改（sys_user_post 以 code 关联，改码断链）；</li>
 *   <li>关联用户数一次聚合查询填充，删除前校验。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PostServiceImpl implements PostService {

    private final SysPostMapper postMapper;
    private final SysUserPostMapper userPostMapper;

    @Override
    public List<PostVO> list() {
        List<SysPost> posts = postMapper.selectList(
                new LambdaQueryWrapper<SysPost>().orderByAsc(SysPost::getSort).orderByAsc(SysPost::getId));
        if (posts.isEmpty()) {
            return List.of();
        }
        // 一次聚合取各岗位关联用户数，避免 N+1
        List<SysUserPost> links = userPostMapper.selectList(null);
        Map<String, Long> countByCode = links.stream()
                .filter(l -> l.getPostCode() != null)
                .collect(Collectors.groupingBy(SysUserPost::getPostCode, Collectors.counting()));
        return posts.stream().map(p -> toVO(p, countByCode.getOrDefault(p.getPostCode(), 0L))).toList();
    }

    @Override
    public PostVO create(PostDTO dto) {
        Long count = postMapper.selectCount(
                new LambdaQueryWrapper<SysPost>().eq(SysPost::getPostCode, dto.getPostCode()));
        if (count != null && count > 0) {
            throw new BusinessException("400", "岗位编码已存在");
        }
        SysPost post = new SysPost();
        post.setPostCode(dto.getPostCode());
        post.setPostName(dto.getPostName());
        post.setSort(dto.getSort() == null ? 0 : dto.getSort());
        post.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        post.setRemark(dto.getRemark());
        post.setCreateTime(LocalDateTime.now());
        post.setUpdateTime(LocalDateTime.now());
        postMapper.insert(post);
        log.info("新增岗位 {} (id={})", post.getPostCode(), post.getId());
        return toVO(post, 0L);
    }

    @Override
    public PostVO update(PostDTO dto) {
        if (dto.getPostId() == null) {
            throw new BusinessException("400", "postId 不能为空");
        }
        SysPost post = postMapper.selectById(dto.getPostId());
        if (post == null) {
            throw new BusinessException("404", "岗位不存在");
        }
        // postCode 创建后不可修改（关联表以 code 关联，改码断链）
        if (!Objects.equals(post.getPostCode(), dto.getPostCode())) {
            throw new BusinessException("400", "岗位编码不可修改");
        }
        // 名称可重复（如多部门同名岗位），仅名称/排序/状态/备注可改
        post.setPostName(dto.getPostName());
        post.setSort(dto.getSort() == null ? post.getSort() : dto.getSort());
        post.setStatus(dto.getStatus() == null ? post.getStatus() : dto.getStatus());
        post.setRemark(dto.getRemark());
        post.setUpdateTime(LocalDateTime.now());
        postMapper.updateById(post);
        log.info("编辑岗位 {} (id={})", post.getPostCode(), post.getId());
        return toVO(post, countUsers(post.getPostCode()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long postId) {
        if (postId == null) {
            throw new BusinessException("400", "postId 不能为空");
        }
        SysPost post = postMapper.selectById(postId);
        if (post == null) {
            throw new BusinessException("404", "岗位不存在");
        }
        Long bound = countUsers(post.getPostCode());
        if (bound != null && bound > 0) {
            throw new BusinessException("400", "岗位已关联 " + bound + " 个用户，请先解除关联");
        }
        postMapper.deleteById(postId);
        // 保险清理（正常路径 count=0 无残留行；防御历史脏数据）
        userPostMapper.delete(new LambdaQueryWrapper<SysUserPost>().eq(SysUserPost::getPostCode, post.getPostCode()));
        log.info("删除岗位 {} (id={})", post.getPostCode(), postId);
    }

    private Long countUsers(String postCode) {
        return userPostMapper.selectCount(
                new LambdaQueryWrapper<SysUserPost>().eq(SysUserPost::getPostCode, postCode));
    }

    private PostVO toVO(SysPost post, Long userCount) {
        PostVO vo = new PostVO();
        vo.setPostId(post.getId());
        vo.setPostCode(post.getPostCode());
        vo.setPostName(post.getPostName());
        vo.setSort(post.getSort());
        vo.setStatus(post.getStatus());
        vo.setRemark(post.getRemark());
        vo.setUserCount(userCount);
        vo.setCreateTime(post.getCreateTime());
        vo.setUpdateTime(post.getUpdateTime());
        return vo;
    }
}
