package com.cqcnihao.bigx.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 在线用户视图对象（/auth/online/list）
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OnlineUserVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long userId;

    private String username;

    private String nickname;

    /** 登录设备（Sa-Token device，未指定时为 default） */
    private String device;

    /** token 剩余有效期（秒），-1 表示永不过期 */
    private Long tokenTimeout;
}
