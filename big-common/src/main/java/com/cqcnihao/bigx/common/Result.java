package com.cqcnihao.bigx.common;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 统一响应结果实现类
 * 实现 IResult 接口，提供标准的响应格式
 *
 * @param <T> 数据类型
 * @author bigweb
 */
@Data
@NoArgsConstructor
public class Result<T> implements IResult<T> {
    
    private static final long serialVersionUID = 1L;

    /** 是否成功 */
    private boolean success;
    
    /** 响应码 */
    private String code;
    
    /** 响应消息 */
    private String message;
    
    /** 响应数据 */
    private T data;
    
    /** 时间戳 */
    private long timestamp;

    // ==================== 兼容旧版静态方法 ====================
    // 这些方法委托给 IResult 接口的静态方法，保持向后兼容。
    // 由于 IResult 静态工厂返回 IResult<T>，而各 Controller 方法签名为 Result<T>，
    // 这里保留 Result<T> 返回类型的兼容工厂；新代码如果返回类型为 IResult<T>，
    // 可直接使用 IResult.success()/error()/fail()。

    /**
     * 成功响应（无数据）
     */
    public static <T> Result<T> success() {
        return from(IResult.success());
    }

    /**
     * 成功响应（带数据）
     */
    public static <T> Result<T> success(T data) {
        return from(IResult.success(data));
    }

    /**
     * 成功响应（带消息和数据）
     */
    public static <T> Result<T> success(String message, T data) {
        return from(IResult.success(message, data));
    }

    /**
     * 失败响应（无消息）
     */
    public static <T> Result<T> error() {
        return from(IResult.error());
    }

    /**
     * 失败响应（带消息）
     */
    public static <T> Result<T> error(String message) {
        return from(IResult.error(message));
    }

    /**
     * 失败响应（带错误码和消息）
     */
    public static <T> Result<T> error(String code, String message) {
        return from(IResult.error(code, message));
    }

    /**
     * 失败响应（fail 作为 error 的别名）
     */
    public static <T> Result<T> fail() {
        return from(IResult.fail());
    }

    /**
     * 失败响应（带消息）
     */
    public static <T> Result<T> fail(String message) {
        return from(IResult.fail(message));
    }

    /**
     * 失败响应（带错误码和消息）
     */
    public static <T> Result<T> fail(String code, String message) {
        return from(IResult.fail(code, message));
    }

    /**
     * 将 IResult 字段复制到 Result，避免 raw 类型转换带来的 unchecked 警告
     */
    private static <T> Result<T> from(IResult<T> source) {
        Result<T> result = new Result<>();
        result.setSuccess(source.isSuccess());
        result.setCode(source.getCode());
        result.setMessage(source.getMessage());
        result.setData(source.getData());
        result.setTimestamp(source.getTimestamp());
        return result;
    }
}
