package com.cqcnihao.bigx.auth.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cqcnihao.bigx.auth.dto.ChangePasswordDTO;
import com.cqcnihao.bigx.auth.dto.ProfileDTO;
import com.cqcnihao.bigx.auth.dto.ProfileVO;
import com.cqcnihao.bigx.auth.dto.UserDTO;
import com.cqcnihao.bigx.auth.dto.UserVO;
import com.cqcnihao.bigx.auth.entity.SysDept;
import com.cqcnihao.bigx.auth.entity.SysLoginLog;
import com.cqcnihao.bigx.auth.entity.SysPost;
import com.cqcnihao.bigx.auth.entity.SysRole;
import com.cqcnihao.bigx.auth.entity.SysUser;
import com.cqcnihao.bigx.auth.entity.SysUserPost;
import com.cqcnihao.bigx.auth.entity.SysUserRole;
import com.cqcnihao.bigx.auth.mapper.SysDeptMapper;
import com.cqcnihao.bigx.auth.mapper.SysLoginLogMapper;
import com.cqcnihao.bigx.auth.mapper.SysPostMapper;
import com.cqcnihao.bigx.auth.mapper.SysRoleMapper;
import com.cqcnihao.bigx.auth.mapper.SysUserPostMapper;
import com.cqcnihao.bigx.auth.mapper.SysUserMapper;
import com.cqcnihao.bigx.auth.mapper.SysUserRoleMapper;
import com.cqcnihao.bigx.auth.service.UserService;
import com.cqcnihao.bigx.core.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 用户管理实现。
 * <p>
 * 关键约束（真实库结构决定）：
 * <ul>
 *   <li>sys_user_role 以 role_code 关联（无 role_id 列），前端穿梭框提交 roleIds，
 *       落库前做 sys_role.id → role_code 映射，回显时做反向映射；</li>
 *   <li>密码 BCrypt 存储，任何接口不回传；</li>
 *   <li>内置 admin（id=1）不可删除、admin 角色不可摘除。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    /** 初始密码（重置密码用），与 admin 种子数据一致 */
    private static final String DEFAULT_PASSWORD = "admin123";

    /** 内置超级管理员用户 ID */
    private static final long ADMIN_USER_ID = 1L;

    /** 内置超级管理员角色编码 */
    private static final String ADMIN_ROLE_CODE = "admin";

    /** 密码盐随机源 */
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysPostMapper postMapper;
    private final SysUserPostMapper userPostMapper;
    private final SysDeptMapper deptMapper;
    private final SysLoginLogMapper loginLogMapper;

    @Override
    public IPage<UserVO> page(long current, long size, String keyword) {
        Page<SysUser> page = userMapper.selectPage(new Page<>(current, size),
                new LambdaQueryWrapper<SysUser>()
                        .and(StringUtils.hasText(keyword), w -> w
                                .like(SysUser::getUsername, keyword)
                                .or()
                                .like(SysUser::getNickname, keyword))
                        .orderByAsc(SysUser::getId));
        List<UserVO> vos = page.getRecords().stream().map(this::toVO).toList();
        Map<Long, List<Long>> roleMap = loadRoleIdsByUserIds(
                vos.stream().map(UserVO::getUserId).toList());
        Map<Long, List<Long>> postMap = loadPostIdsByUserIds(
                vos.stream().map(UserVO::getUserId).toList());
        Map<Long, String> deptMap = loadDeptNamesByDeptIds(
                vos.stream().map(UserVO::getDeptId).filter(Objects::nonNull).distinct().toList());
        vos.forEach(vo -> {
            vo.setRoleIds(roleMap.getOrDefault(vo.getUserId(), List.of()));
            vo.setPostIds(postMap.getOrDefault(vo.getUserId(), List.of()));
            vo.setDeptName(deptMap.get(vo.getDeptId()));
        });
        Page<UserVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(vos);
        return result;
    }

    @Override
    public UserVO getById(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException("404", "用户不存在");
        }
        return attachRoleIdsAndDept(toVO(user));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO create(UserDTO dto) {
        Long count = userMapper.selectCount(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, dto.getUsername()));
        if (count != null && count > 0) {
            throw new BusinessException("400", "用户名已存在");
        }
        String password = dto.getPassword() == null ? null : dto.getPassword().trim();
        if (!StringUtils.hasText(password)) {
            throw new BusinessException("400", "初始密码不能为空");
        }
        if (password.length() < 4 || password.length() > 128) {
            throw new BusinessException("400", "密码长度 4-128 位");
        }
        SysUser user = new SysUser();
        user.setUsername(dto.getUsername());
        user.setNickname(dto.getNickname());
        user.setSalt(newSalt());
        user.setPassword(hashPassword(user.getSalt(), password));
        user.setEmail(dto.getEmail());
        user.setPhone(dto.getPhone());
        user.setDeptId(dto.getDeptId());
        user.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        // 单租户阶段固定默认租户（sys_tenant 种子数据 id=default）
        user.setTenantId("default");
        userMapper.insert(user);
        // 岗位全量覆盖（postIds=null 时不操作岗位，与前端未启用岗位选择的场景兼容）
        if (dto.getPostIds() != null) {
            assignPosts(user.getId(), dto.getPostIds());
        }
        log.info("新增用户 {} (id={})", user.getUsername(), user.getId());
        return attachRoleIdsAndDept(toVO(user));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO update(UserDTO dto) {
        if (dto.getUserId() == null) {
            throw new BusinessException("400", "userId 不能为空");
        }
        SysUser user = userMapper.selectById(dto.getUserId());
        if (user == null) {
            throw new BusinessException("404", "用户不存在");
        }
        // 纵深防御（高风险#2）：目标为内置 admin 时仅允许 admin 本人操作，
        // 防止持有 auth:user:update 权限的低权角色篡改 admin 密码/禁用 admin
        if (dto.getUserId() == ADMIN_USER_ID
                && StpUtil.getLoginIdAsLong() != ADMIN_USER_ID) {
            throw new BusinessException("403", "内置管理员账号仅允许本人修改");
        }
        // username 不可修改（前端编辑态已禁用，后端双保险忽略该字段）
        if (StringUtils.hasText(dto.getNickname())) {
            user.setNickname(dto.getNickname());
        }
        String password = dto.getPassword() == null ? null : dto.getPassword().trim();
        if (StringUtils.hasText(password)) {
            if (password.length() < 4 || password.length() > 128) {
                throw new BusinessException("400", "密码长度 4-128 位");
            }
            user.setSalt(newSalt());
            user.setPassword(hashPassword(user.getSalt(), password));
        }
        user.setEmail(dto.getEmail());
        user.setPhone(dto.getPhone());
        user.setDeptId(dto.getDeptId());
        if (dto.getStatus() != null) {
            user.setStatus(dto.getStatus());
        }
        userMapper.updateById(user);
        if (dto.getPostIds() != null) {
            assignPosts(user.getId(), dto.getPostIds());
        }
        log.info("编辑用户 {} (id={})", user.getUsername(), user.getId());
        return attachRoleIdsAndDept(toVO(user));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (id == null) {
            throw new BusinessException("400", "userId 不能为空");
        }
        if (id == ADMIN_USER_ID) {
            throw new BusinessException("403", "内置管理员不允许删除");
        }
        if (id == StpUtil.getLoginIdAsLong()) {
            throw new BusinessException("403", "不能删除当前登录账号");
        }
        if (userMapper.selectById(id) == null) {
            throw new BusinessException("404", "用户不存在");
        }
        userMapper.deleteById(id);
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, id));
        // 清理岗位关联（防孤儿行导致岗位计数虚高）
        userPostMapper.delete(new LambdaQueryWrapper<SysUserPost>().eq(SysUserPost::getUserId, id));
        log.info("删除用户 id={}", id);
    }

    @Override
    public void kickout(Long userId) {
        if (userId == null) {
            throw new BusinessException("400", "userId 不能为空");
        }
        if (userId == StpUtil.getLoginIdAsLong()) {
            throw new BusinessException("403", "不能踢出当前登录账号");
        }
        // 纵深防御（高风险#2）：admin 不可被其他账号踢下线
        if (userId == ADMIN_USER_ID) {
            throw new BusinessException("403", "内置管理员不允许被踢出");
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("404", "用户不存在");
        }
        // StpUtil.kickout：仅踢下线（会话标记为被踢），不清除账号数据；目标用户下次请求即失效
        StpUtil.kickout(userId);
        // 审计补全：强制退出落 sys_login_log（login_status=3，此前为预留值无写入点）
        recordForcedLogout(userId, user.getUsername());
        log.info("踢人下线: userId={} username={}", userId, user.getUsername());
    }

    // ------------------------------------------------------------------
    // 个人信息自助（/auth/profile，登录即可，无权限码）
    // ------------------------------------------------------------------

    @Override
    public ProfileVO getProfile(Long userId) {
        return toProfileVO(requireUser(userId));
    }

    @Override
    public ProfileVO updateProfile(Long userId, ProfileDTO dto) {
        SysUser user = requireUser(userId);
        if (dto.getNickname() != null) {
            user.setNickname(dto.getNickname().trim());
        }
        if (dto.getEmail() != null) {
            user.setEmail(dto.getEmail().trim());
        }
        if (dto.getPhone() != null) {
            user.setPhone(dto.getPhone().trim());
        }
        userMapper.updateById(user);
        log.info("自助修改资料: userId={} username={}", userId, user.getUsername());
        return toProfileVO(user);
    }

    @Override
    public void changePassword(Long userId, ChangePasswordDTO dto) {
        // 常规 selectById 因 password 列 select=false 不含哈希，改密校验必须走显式全列查询
        SysUser full = userMapper.selectByIdWithPassword(userId);
        if (full == null) {
            throw new BusinessException("404", "用户不存在");
        }
        if (!verifyPassword(dto.getOldPassword(), full.getPassword(), full.getSalt())) {
            throw new BusinessException("400", "旧密码不正确");
        }
        if (verifyPassword(dto.getNewPassword(), full.getPassword(), full.getSalt())) {
            throw new BusinessException("400", "新密码不能与旧密码相同");
        }
        // 变更密码同时轮换盐（新盐 + 新哈希），旧哈希彻底失效
        String salt = newSalt();
        full.setSalt(salt);
        full.setPassword(hashPassword(salt, dto.getNewPassword()));
        userMapper.updateById(full);
        // 踢当前会话下线强制重新登录：改密后旧 token 立即失效，防止会话被劫持后继续使用
        StpUtil.logout(userId);
        log.info("自助修改密码成功: userId={} username={}", userId, full.getUsername());
    }

    /** 查用户，不存在抛 404（自助入口 userId 来自登录态，不来自参数，无越权面） */
    private SysUser requireUser(Long userId) {
        if (userId == null) {
            throw new BusinessException("400", "userId 不能为空");
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("404", "用户不存在");
        }
        return user;
    }

    /** 个人信息 VO 组装（部门名一次联查；roles 取 code 列表） */
    private ProfileVO toProfileVO(SysUser user) {
        ProfileVO vo = new ProfileVO();
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setEmail(user.getEmail());
        vo.setPhone(user.getPhone());
        vo.setDeptId(user.getDeptId());
        if (user.getDeptId() != null) {
            SysDept dept = deptMapper.selectById(user.getDeptId());
            vo.setDeptName(dept == null ? null : dept.getDeptName());
        }
        List<String> roles = userMapper.selectRoleCodesByUserId(user.getId());
        vo.setRoles(roles != null ? roles : List.of());
        vo.setLastLoginTime(user.getLastLoginTime());
        vo.setLastLoginIp(user.getLastLoginIp());
        vo.setCreateTime(user.getCreateTime());
        return vo;
    }

    /** 旧密码校验（与 AuthServiceImpl.verifyPassword 同语义：兼容 {bcrypt} 前缀与无盐存量数据） */
    private boolean verifyPassword(String raw, String stored, String salt) {
        if (raw == null || stored == null) {
            return false;
        }
        String hash = stored.startsWith("{bcrypt}") ? stored.substring(8) : stored;
        if (!hash.startsWith("$2a$") && !hash.startsWith("$2b$") && !hash.startsWith("$2y$")) {
            return false;
        }
        String candidate = (salt == null || salt.isBlank()) ? raw : salt + raw;
        try {
            return BCrypt.checkpw(candidate, hash);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** 强制退出审计：login_status=3，failReason 记录操作者；审计失败不阻断踢人动作 */
    private void recordForcedLogout(Long targetUserId, String targetUsername) {
        try {
            SysLoginLog entity = new SysLoginLog();
            entity.setUserId(targetUserId);
            entity.setUsername(targetUsername != null && targetUsername.length() > 64
                    ? targetUsername.substring(0, 64) : targetUsername);
            entity.setLoginStatus(3);
            entity.setFailReason("管理员 " + StpUtil.getLoginIdAsLong() + " 强制下线");
            entity.setLoginTime(java.time.LocalDateTime.now());
            loginLogMapper.insert(entity);
        } catch (Exception e) {
            log.warn("强制退出审计写入失败: targetUserId={}", targetUserId, e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignRoles(Long userId, List<Long> roleIds) {
        if (userId == null) {
            throw new BusinessException("400", "userId 不能为空");
        }
        if (userMapper.selectById(userId) == null) {
            throw new BusinessException("404", "用户不存在");
        }
        Set<Long> wantedIds = roleIds == null ? Set.of()
                : new HashSet<>(roleIds.stream().filter(Objects::nonNull).toList());
        List<SysRole> roles = wantedIds.isEmpty() ? List.of()
                : roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                        .in(SysRole::getId, wantedIds)
                        .eq(SysRole::getStatus, 1));
        if (roles.size() != wantedIds.size()) {
            throw new BusinessException("400", "包含不存在或已禁用的角色");
        }
        Set<String> roleCodes = roles.stream().map(SysRole::getRoleCode).collect(Collectors.toSet());
        // 保护：内置 admin 的 admin 角色不可摘除（防止误操作导致系统失去管理员）
        if (userId == ADMIN_USER_ID) {
            roleCodes.add(ADMIN_ROLE_CODE);
        }
        // 全量覆盖式分配
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, userId));
        for (String roleCode : roleCodes) {
            SysUserRole ur = new SysUserRole();
            ur.setUserId(userId);
            ur.setRoleCode(roleCode);
            userRoleMapper.insert(ur);
        }
        log.info("用户 id={} 分配角色: {}", userId, roleCodes);
    }

    @Override
    public void resetPassword(Long userId) {
        if (userId == null) {
            throw new BusinessException("400", "userId 不能为空");
        }
        // 纵深防御（高风险#2）：admin 密码不允许经重置入口降级为已知初始值
        if (userId == ADMIN_USER_ID) {
            throw new BusinessException("403", "内置管理员密码不允许重置，请登录后自行修改");
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("404", "用户不存在");
        }
        user.setSalt(newSalt());
        user.setPassword(hashPassword(user.getSalt(), DEFAULT_PASSWORD));
        userMapper.updateById(user);
        log.warn("用户 {} (id={}) 密码已被重置为初始密码", user.getUsername(), userId);
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    /** 生成 16 字节 hex 密码盐（登录侧校验 BCrypt(salt+明文) 与之配对） */
    private String newSalt() {
        byte[] bytes = new byte[16];
        SECURE_RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    /** 加盐 BCrypt：hash = BCrypt(salt + 明文)。salt 为空时退化为纯 BCrypt（不应发生） */
    private String hashPassword(String salt, String rawPassword) {
        return BCrypt.hashpw(salt + rawPassword, BCrypt.gensalt());
    }

    private UserVO toVO(SysUser user) {
        UserVO vo = new UserVO();
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setEmail(user.getEmail());
        vo.setPhone(user.getPhone());
        vo.setDeptId(user.getDeptId());
        vo.setTenantId(user.getTenantId());
        vo.setStatus(user.getStatus());
        vo.setCreateTime(user.getCreateTime());
        vo.setLastLoginTime(user.getLastLoginTime());
        vo.setLastLoginIp(user.getLastLoginIp());
        return vo;
    }

    /** 单个 VO 同时回填 roleIds + deptName（getById / create / update 返回用） */
    private UserVO attachRoleIdsAndDept(UserVO vo) {
        vo.setRoleIds(loadRoleIdsByUserIds(List.of(vo.getUserId()))
                .getOrDefault(vo.getUserId(), List.of()));
        vo.setPostIds(userPostMapper.selectPostIdsByUserId(vo.getUserId()));
        vo.setDeptName(attachDeptName(vo).getDeptName());
        return vo;
    }

    /**
     * 岗位全量覆盖式分配（对齐 assignRoles 惯例）：postIds → sys_post.id 校验并映射 post_code 落库。
     * 不存在或已禁用的岗位拒绝；postIds 为空列表 = 清空全部岗位。
     */
    private void assignPosts(Long userId, List<Long> postIds) {
        Set<Long> wantedIds = postIds == null ? Set.of()
                : new HashSet<>(postIds.stream().filter(Objects::nonNull).toList());
        List<SysPost> posts = wantedIds.isEmpty() ? List.of()
                : postMapper.selectList(new LambdaQueryWrapper<SysPost>()
                        .in(SysPost::getId, wantedIds)
                        .eq(SysPost::getStatus, 1));
        if (posts.size() != wantedIds.size()) {
            throw new BusinessException("400", "包含不存在或已禁用的岗位");
        }
        userPostMapper.delete(new LambdaQueryWrapper<SysUserPost>().eq(SysUserPost::getUserId, userId));
        for (SysPost post : posts) {
            SysUserPost up = new SysUserPost();
            up.setUserId(userId);
            up.setPostCode(post.getPostCode());
            userPostMapper.insert(up);
        }
        log.info("用户 id={} 分配岗位: {}", userId,
                posts.stream().map(SysPost::getPostCode).toList());
    }

    /** 单个 VO 回填 deptName */
    private UserVO attachDeptName(UserVO vo) {
        if (vo.getDeptId() != null) {
            SysDept dept = deptMapper.selectById(vo.getDeptId());
            if (dept != null) {
                vo.setDeptName(dept.getDeptName());
            }
        }
        return vo;
    }

    /** 批量查询 deptId → deptName 映射（page 列表用，避免 N+1） */
    private Map<Long, String> loadDeptNamesByDeptIds(List<Long> deptIds) {
        if (deptIds.isEmpty()) {
            return Map.of();
        }
        return deptMapper.selectBatchIds(deptIds).stream()
                .collect(Collectors.toMap(SysDept::getId, SysDept::getDeptName, (a, b) -> a));
    }

    /** 批量查询 userId → postIds 映射（page 列表回显岗位，避免 N+1） */
    private Map<Long, List<Long>> loadPostIdsByUserIds(List<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        List<SysUserPost> links = userPostMapper.selectList(
                new LambdaQueryWrapper<SysUserPost>().in(SysUserPost::getUserId, userIds));
        if (links.isEmpty()) {
            return Map.of();
        }
        List<SysPost> posts = postMapper.selectList(new LambdaQueryWrapper<SysPost>()
                .in(SysPost::getPostCode, links.stream().map(SysUserPost::getPostCode).distinct().toList()));
        Map<String, Long> codeToId = posts.stream()
                .collect(Collectors.toMap(SysPost::getPostCode, SysPost::getId, (a, b) -> a));
        Map<Long, List<Long>> result = new HashMap<>();
        for (SysUserPost link : links) {
            Long postId = codeToId.get(link.getPostCode());
            if (postId != null) {
                result.computeIfAbsent(link.getUserId(), k -> new java.util.ArrayList<>()).add(postId);
            }
        }
        return result;
    }

    private Map<Long, List<Long>> loadRoleIdsByUserIds(List<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        List<SysUserRole> links = userRoleMapper.selectList(
                new LambdaQueryWrapper<SysUserRole>().in(SysUserRole::getUserId, userIds));
        if (links.isEmpty()) {
            return Map.of();
        }
        Map<String, Long> codeToId = roleMapper.selectList(null).stream()
                .collect(Collectors.toMap(SysRole::getRoleCode, SysRole::getId, (a, b) -> a));
        Map<Long, List<Long>> result = new HashMap<>();
        for (SysUserRole link : links) {
            Long roleId = codeToId.get(link.getRoleCode());
            if (roleId != null) {
                result.computeIfAbsent(link.getUserId(), k -> new java.util.ArrayList<>()).add(roleId);
            }
        }
        return result;
    }
}