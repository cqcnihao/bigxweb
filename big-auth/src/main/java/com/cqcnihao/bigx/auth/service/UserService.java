package com.cqcnihao.bigx.auth.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.auth.dto.ChangePasswordDTO;
import com.cqcnihao.bigx.auth.dto.ProfileDTO;
import com.cqcnihao.bigx.auth.dto.ProfileVO;
import com.cqcnihao.bigx.auth.dto.UserDTO;
import com.cqcnihao.bigx.auth.dto.UserVO;

import java.util.List;

/**
 * 用户管理服务（对齐前端 api/user.js 的 8 个端点契约 + 个人信息自助端点）
 */
public interface UserService {

    /** 分页查询（keyword 模糊匹配 用户名/昵称） */
    IPage<UserVO> page(long current, long size, String keyword);

    /** 按 ID 查询（含 roleIds） */
    UserVO getById(Long id);

    /** 新增用户（username 唯一，密码 BCrypt 存储） */
    UserVO create(UserDTO dto);

    /** 编辑用户（username 不可改；password 为空则不修改） */
    UserVO update(UserDTO dto);

    /** 删除用户（内置 admin 与当前登录人不可删） */
    void delete(Long id);

    /** 分配角色（全量覆盖式；roleIds 为 sys_role.id 列表，落库转 role_code） */
    void assignRoles(Long userId, List<Long> roleIds);

    /** 重置密码为初始密码 admin123 */
    void resetPassword(Long userId);

    /** 踢人下线（Sa-Token kickout，目标用户再次请求时收到"已被踢下线"） */
    void kickout(Long userId);

    // ------------------- 个人信息自助（/auth/profile，登录即可，无权限码） -------------------

    /** 当前登录人完整资料（含部门名/角色/最近登录，不回传密码/盐） */
    ProfileVO getProfile(Long userId);

    /** 自助修改资料：仅昵称/邮箱/手机号（username/部门/角色/状态不可经此变更） */
    ProfileVO updateProfile(Long userId, ProfileDTO dto);

    /** 自助修改密码：验证旧密码 → 新盐重哈希 → 踢当前会话下线强制重新登录 */
    void changePassword(Long userId, ChangePasswordDTO dto);
}
