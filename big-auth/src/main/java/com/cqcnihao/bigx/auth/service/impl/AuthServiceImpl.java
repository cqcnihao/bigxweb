package com.cqcnihao.bigx.auth.service.impl;

import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpUtil;
import com.anji.captcha.model.common.ResponseModel;
import com.anji.captcha.model.vo.CaptchaVO;
import com.anji.captcha.service.CaptchaService;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.cqcnihao.bigx.auth.dto.LoginDTO;
import com.cqcnihao.bigx.auth.dto.LoginVO;
import com.cqcnihao.bigx.auth.entity.SysLoginLog;
import com.cqcnihao.bigx.auth.entity.SysUser;
import com.cqcnihao.bigx.auth.mapper.SysLoginLogMapper;
import com.cqcnihao.bigx.auth.mapper.SysUserMapper;
import com.cqcnihao.bigx.auth.service.AuthService;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.wf.captcha.SpecCaptcha;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    /** 验证码有效期（分钟） */
    private static final long CAPTCHA_TTL_MINUTES = 5;

    /** 连续失败次数上限，达到后锁定账号 */
    @Value("${big.auth.security.max-fail-count:5}")
    private int maxFailCount = 5;
    /** 账号锁定时长（分钟） */
    @Value("${big.auth.security.lock-minutes:10}")
    private long lockMinutes = 10;
    /** 同一 IP 登录失败次数上限（防止换账号爆破，也防止恶意锁死他人账号） */
    @Value("${big.auth.security.max-ip-fail-count:20}")
    private int maxIpFailCount = 20;
    /** IP 维度失败计数窗口（分钟） */
    @Value("${big.auth.security.ip-fail-window-minutes:10}")
    private long ipFailWindowMinutes = 10;
    /** 同一 IP 每分钟验证码请求上限 */
    @Value("${big.auth.security.max-captcha-per-minute:30}")
    private int maxCaptchaPerMinute = 30;
    /** 是否强制滑动验证码（默认关=兼容旧客户端；开=登录必须携带 AJ-Captcha 凭证） */
    @Value("${big.auth.security.sliding-captcha-required:false}")
    private boolean slidingCaptchaRequired = false;

    private static final String CAPTCHA_KEY_PREFIX = "auth:captcha:";
    private static final String LOGIN_FAIL_PREFIX = "auth:login:fail:";
    private static final String LOGIN_LOCK_PREFIX = "auth:login:lock:";
    private static final String CAPTCHA_IP_PREFIX = "auth:captcha:ip:";
    private static final String LOGIN_IP_FAIL_PREFIX = "auth:login:ip:";

    /** 登录审计状态枚举（sys_login_log.login_status）：3-强制退出 / 4-其他异常 为预留值，暂无写入点 */
    private static final int LOGIN_STATUS_FAIL = 0;
    private static final int LOGIN_STATUS_SUCCESS = 1;
    private static final int LOGIN_STATUS_LOGOUT = 2;

    private final SysUserMapper userMapper;
    private final SysLoginLogMapper loginLogMapper;
    private final StringRedisTemplate redisTemplate;
    private final CaptchaService captchaService;

    @Override
    public Map<String, String> captcha() {
        String ip = resolveClientIp();
        checkIpRateLimit(CAPTCHA_IP_PREFIX + ip, maxCaptchaPerMinute, 1,
                "验证码请求过于频繁，请稍后再试");

        SpecCaptcha captcha = new SpecCaptcha(130, 48, 4);
        String key = UUID.randomUUID().toString();
        redisTemplate.opsForValue().set(CAPTCHA_KEY_PREFIX + key,
                captcha.text().toLowerCase(), CAPTCHA_TTL_MINUTES, TimeUnit.MINUTES);
        Map<String, String> data = new HashMap<>(2);
        data.put("captchaKey", key);
        data.put("captchaBase64", captcha.toBase64());
        return data;
    }

    /**
     * 登录入口：统一登录审计埋点（成功/失败均落 sys_login_log），
     * 实际校验链路在 doLogin；审计写入失败不影响登录主流程。
     */
    @Override
    public LoginVO login(LoginDTO dto) {
        String ip = resolveClientIp();
        try {
            LoginVO vo = doLogin(dto, ip);
            recordLoginLog(vo.getUserId(), dto.getUsername(), LOGIN_STATUS_SUCCESS, null, ip);
            return vo;
        } catch (BusinessException e) {
            recordLoginLog(null, dto.getUsername(), LOGIN_STATUS_FAIL, e.getMessage(), ip);
            throw e;
        }
    }

    private LoginVO doLogin(LoginDTO dto, String ip) {
        if (isIpBlocked(ip)) {
            log.warn("IP {} 登录尝试过于频繁，已临时拒绝", ip);
            throw new BusinessException("429", "登录尝试过于频繁，请稍后再试");
        }

        String username = dto.getUsername();
        // 先查账号锁再消费验证码：锁定账号不应白白烧掉一个图形验证码
        if (Boolean.TRUE.equals(redisTemplate.hasKey(LOGIN_LOCK_PREFIX + username))) {
            throw new BusinessException("429", "登录失败次数过多，账号已锁定，请稍后再试");
        }

        verifyCaptcha(dto);

        SysUser user = userMapper.selectByUsernameWithRoles(username);
        // 用户不存在与密码错误统一报错并计数，避免暴露账号是否存在
        // 盐校验：salt 非空 → BCrypt(salt+明文)；存量无盐数据按原 BCrypt 校验
        if (user == null || !verifyPassword(dto.getPassword(), user.getPassword(), user.getSalt())) {
            recordLoginFail(username, ip);
            throw new BusinessException("401", "用户名或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() != 1) {
            throw new BusinessException("403", "账号已被禁用");
        }
        clearLoginFail(username);

        StpUtil.login(user.getId());
        try {
            SaSession session = StpUtil.getSession(false);
            if (session != null) {
                session.set("deptId", user.getDeptId());
                session.set("tenantId", user.getTenantId());
                Integer dataScope = userMapper.selectMinDataScope(user.getId());
                session.set("dataScope", dataScope != null ? dataScope : 4);
            }
        } catch (Exception e) {
            log.warn("Session 写入跳过: {}", e.getMessage());
        }
        List<String> roles = userMapper.selectRoleCodesByUserId(user.getId());
        List<String> permissions = userMapper.selectPermissionCodesByUserId(user.getId());

        // 只更新 last_login_time / last_login_ip 两列，避免整行回写在并发下覆盖其他字段变更
        userMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                .eq(SysUser::getId, user.getId())
                .set(SysUser::getLastLoginTime, LocalDateTime.now())
                .set(SysUser::getLastLoginIp, ip));

        log.info("用户 {} 登录成功", username);

        LoginVO vo = new LoginVO();
        vo.setToken(StpUtil.getTokenValue());
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setRoles(roles != null ? roles : Collections.emptyList());
        vo.setPermissions(permissions != null ? permissions : Collections.emptyList());
        vo.setTokenTimeout(StpUtil.getTokenTimeout());
        vo.setDeptId(user.getDeptId());
        vo.setTenantId(user.getTenantId());
        try {
            SaSession sess = StpUtil.getSession(false);
            vo.setDataScope(sess != null ? (Integer) sess.get("dataScope") : null);
        } catch (Exception ignored) {
        }
        return vo;
    }

    /**
     * 登录审计埋点：成功/失败均落 sys_login_log（审计旁路，异常只 WARN 不上抛）。
     * username/failReason/UA 均按表列长度截断，避免插库报错。
     */
    private void recordLoginLog(Long userId, String username, int status, String failReason, String ip) {
        try {
            SysLoginLog entity = new SysLoginLog();
            entity.setUserId(userId);
            entity.setUsername(truncate(username, 64));
            entity.setLoginStatus(status);
            entity.setFailReason(truncate(failReason, 256));
            entity.setLoginIp(ip);
            // login_location 归属地预留，暂不填
            entity.setUserAgent(truncate(resolveUserAgent(), 512));
            entity.setLoginTime(LocalDateTime.now());
            loginLogMapper.insert(entity);
        } catch (Exception e) {
            log.warn("登录日志写入失败（不影响主流程）: {}", e.getMessage());
        }
    }

    private String truncate(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }

    private String resolveUserAgent() {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return null;
        }
        return attributes.getRequest().getHeader("User-Agent");
    }

    /**
     * 登出：主动登出记录 login_status=2（退出登录）。
     * 3-强制退出（管理员踢人/会话超时下线）暂无触发点，预留；4-其他异常预留。
     */
    @Override
    public void logout() {
        long userId = StpUtil.getLoginIdAsLong();
        // 先取审计字段再销毁会话（logout 后 StpUtil 会话不可用）
        String username = null;
        SysUser user = userMapper.selectById(userId);
        if (user != null) {
            username = user.getUsername();
        }
        String ip = resolveClientIp();
        StpUtil.logout();
        log.info("用户 {} 登出成功", userId);
        recordLoginLog(userId, username, LOGIN_STATUS_LOGOUT, null, ip);
    }

    @Override
    public LoginVO getCurrentUser() {
        long userId = StpUtil.getLoginIdAsLong();
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("401", "用户不存在");
        }
        List<String> roles = userMapper.selectRoleCodesByUserId(userId);
        List<String> permissions = userMapper.selectPermissionCodesByUserId(userId);

        LoginVO vo = new LoginVO();
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setRoles(roles != null ? roles : Collections.emptyList());
        vo.setPermissions(permissions != null ? permissions : Collections.emptyList());
        vo.setTokenTimeout(StpUtil.getTokenTimeout());
        vo.setDeptId(user.getDeptId());
        vo.setTenantId(user.getTenantId());
        try {
            SaSession sess = StpUtil.getSession(false);
            if (sess != null) {
                Object ds = sess.get("dataScope");
                vo.setDataScope(ds != null ? (Integer) ds : null);
            } else {
                Integer dataScope = userMapper.selectMinDataScope(userId);
                vo.setDataScope(dataScope != null ? dataScope : 4);
            }
        } catch (Exception ignored) {
        }
        return vo;
    }

    /**
     * 校验验证码（两步）：① 字符图验证码（captchaKey/captchaCode）在前；
     * ② 携带 captchaVerification 凭证时，行为验证（AJ-Captcha 滑动拼图）作为第二道校验。
     * 两者任一失败都直接拒绝登录；未携带凭证时仅走字符图（兼容旧客户端/单测）。
     */
    private void verifyCaptcha(LoginDTO dto) {
        verifyImageCaptcha(dto.getCaptchaKey(), dto.getCaptchaCode());
        if (StringUtils.hasText(dto.getCaptchaVerification())) {
            verifyAjCaptcha(dto.getCaptchaVerification());
        } else if (slidingCaptchaRequired) {
            // 中危修复：滑动验证码不再可被"不携带凭证"绕过，防爆破强度不再退化为 4 位字符图
            throw new BusinessException("400", "请完成滑块验证后登录");
        }
    }

    /**
     * AJ-Captcha 二次校验：check 阶段换取的凭证在服务端一次性消费（Redis 键删除），
     * 重复提交 / 超过 180 秒都会被拒绝，防止凭证重放
     */
    private void verifyAjCaptcha(String captchaVerification) {
        CaptchaVO captchaVO = new CaptchaVO();
        captchaVO.setCaptchaType("blockPuzzle");
        captchaVO.setCaptchaVerification(captchaVerification);
        ResponseModel resp = captchaService.verification(captchaVO);
        if (resp == null || !resp.isSuccess()) {
            log.warn("AJ-Captcha 二次校验失败: code={}, msg={}",
                    resp == null ? "null" : resp.getRepCode(),
                    resp == null ? "" : resp.getRepMsg());
            throw new BusinessException("400", "行为验证失败或已过期，请重新完成滑块验证");
        }
    }

    /**
     * 验证码「取出即删除」的原子操作（GETDEL 语义）。
     * <p>
     * 不直接用 GETDEL 命令：本地/旧版 Redis（&lt; 6.2）不支持该命令
     * （实测报 ERR unknown command 'GETDEL'），Lua 脚本 2.6+ 全版本可用且同样原子。
     */
    private static final DefaultRedisScript<String> GETDEL_SCRIPT = new DefaultRedisScript<>(
            "local v = redis.call('get', KEYS[1]) if v then redis.call('del', KEYS[1]) end return v",
            String.class);

    /** 旧字符图验证码校验；无论对错用完即作废，防止同一验证码被暴力复用 */
    private void verifyImageCaptcha(String captchaKey, String captchaCode) {
        if (!StringUtils.hasText(captchaKey) || !StringUtils.hasText(captchaCode)) {
            throw new BusinessException("400", "验证码不能为空");
        }
        String redisKey = CAPTCHA_KEY_PREFIX + captchaKey;
        // Lua 原子取出并删除：并发登录无法复用同一个验证码（check-then-act 竞态消除）
        String cached;
        try {
            cached = redisTemplate.execute(GETDEL_SCRIPT, List.of(redisKey));
        } catch (DataAccessException e) {
            log.warn("Redis 验证码读取失败，按校验失败处理: key={}", redisKey, e);
            throw new BusinessException("400", "验证码服务暂不可用，请稍后再试");
        }
        if (cached == null || !cached.equalsIgnoreCase(captchaCode.trim())) {
            throw new BusinessException("400", "验证码错误或已过期");
        }
    }

    private void recordLoginFail(String username, String ip) {
        String failKey = LOGIN_FAIL_PREFIX + username;
        Long count = incrementWithTtl(failKey, lockMinutes, TimeUnit.MINUTES);
        if (count != null && count >= maxFailCount) {
            redisTemplate.opsForValue().set(LOGIN_LOCK_PREFIX + username, "1", lockMinutes, TimeUnit.MINUTES);
            redisTemplate.delete(failKey);
            log.warn("账号 {} 连续登录失败 {} 次，锁定 {} 分钟", username, maxFailCount, lockMinutes);
        }
        recordIpFail(ip);
    }

    /** IP 维度失败计数：不锁具体账号，只限制该来源在窗口期内的登录尝试总量 */
    private void recordIpFail(String ip) {
        String ipKey = LOGIN_IP_FAIL_PREFIX + ip;
        Long count = incrementWithTtl(ipKey, ipFailWindowMinutes, TimeUnit.MINUTES);
        if (count != null && count >= maxIpFailCount) {
            log.warn("IP {} 登录失败达到 {} 次，{} 分钟内拒绝其登录请求",
                    ip, maxIpFailCount, ipFailWindowMinutes);
        }
    }

    /**
     * 原子自增并保证 TTL。
     * <p>
     * 修复点①：旧实现「increment 后仅 count==1 才 expire」在 INCR 与 EXPIRE 之间进程崩溃
     * 会留下无 TTL 的孤儿键，导致限流/锁定键永不过期、IP 被永久拉黑——这里对无 TTL 的键补设。
     * 修复点③：Redis 不可用时 fail-open（返回 null 放行并告警），把存储故障降级为限流失效，
     * 而不是让登录接口连锁 500。
     *
     * @return 自增后的计数；Redis 异常时返回 null
     */
    private Long incrementWithTtl(String key, long ttl, TimeUnit unit) {
        try {
            Long count = redisTemplate.opsForValue().increment(key);
            if (count == null) {
                return null;
            }
            // 首次写入设置窗口；无 TTL 的孤儿键补设过期时间（getExpire 判空防 mock/异常路径拆箱 NPE）
            Long ttlSeconds = redisTemplate.getExpire(key);
            if (count == 1L || ttlSeconds == null || ttlSeconds < 0) {
                redisTemplate.expire(key, ttl, unit);
            }
            return count;
        } catch (DataAccessException e) {
            log.warn("Redis 计数失败（限流 fail-open 放行）: key={}", key, e);
            return null;
        }
    }

    private boolean isIpBlocked(String ip) {
        String value;
        try {
            value = redisTemplate.opsForValue().get(LOGIN_IP_FAIL_PREFIX + ip);
        } catch (DataAccessException e) {
            log.warn("Redis 读取 IP 封禁状态失败（fail-open 放行）: ip={}", ip, e);
            return false;
        }
        if (value == null) {
            return false;
        }
        try {
            return Long.parseLong(value) >= maxIpFailCount;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** 固定窗口限流：首次写入时设置窗口 TTL，超限直接抛出 429；Redis 异常时 fail-open 放行 */
    private void checkIpRateLimit(String key, int max, long windowMinutes, String message) {
        Long count = incrementWithTtl(key, windowMinutes, TimeUnit.MINUTES);
        if (count != null && count > max) {
            throw new BusinessException("429", message);
        }
    }

    /**
     * 解析客户端 IP。
     * <p>
     * 经网关转发时 Spring Cloud Gateway 会把真实来源追加到 X-Forwarded-For 末尾，
     * 而首段可被客户端伪造（用于绕过按 IP 的限流），因此这里取最后一段。
     */
    private String resolveClientIp() {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return "unknown";
        }
        HttpServletRequest request = attributes.getRequest();
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            String[] parts = ip.split(",");
            ip = parts[parts.length - 1].trim();
        }
        return StringUtils.hasText(ip) ? ip : "unknown";
    }

    private void clearLoginFail(String username) {
        redisTemplate.delete(LOGIN_FAIL_PREFIX + username);
        redisTemplate.delete(LOGIN_LOCK_PREFIX + username);
    }

    /** 支持 {bcrypt} 前缀与裸 $2a/$2b/$2y bcrypt 散列（存量库为裸格式）；明文或不识别格式一律判定失败。
     *  salt 为用户表盐列：非空时校验 BCrypt(salt+明文)，NULL 时兼容存量无盐哈希 */
    private boolean verifyPassword(String raw, String stored, String salt) {
        // raw 为 null 时 BCrypt.checkpw 会抛 NPE，统一按密码错误处理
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
}