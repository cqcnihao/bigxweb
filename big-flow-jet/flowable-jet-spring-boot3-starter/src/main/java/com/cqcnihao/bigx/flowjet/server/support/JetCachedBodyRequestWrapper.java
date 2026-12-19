package com.cqcnihao.bigx.flowjet.server.support;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * 缓存请求体，使 HMAC 过滤器读入后 Controller 的 @RequestBody 仍可重复读取。
 * ContentCachingRequestWrapper 只能回看已读字节、无法重放，故在此自行缓存。
 */
public class JetCachedBodyRequestWrapper extends HttpServletRequestWrapper {

    private final byte[] body;

    public JetCachedBodyRequestWrapper(HttpServletRequest request, int limit) throws IOException {
        super(request);
        this.body = readLimited(request.getInputStream(), Math.max(1024, limit));
    }

    public byte[] bodyBytes() {
        return body;
    }

    public String bodyUtf8() {
        return new String(body, StandardCharsets.UTF_8);
    }

    @Override
    public ServletInputStream getInputStream() {
        ByteArrayInputStream in = new ByteArrayInputStream(body);
        return new ServletInputStream() {
            @Override public int read() { return in.read(); }
            @Override public int read(byte[] b, int off, int len) { return in.read(b, off, len); }
            @Override public boolean isFinished() { return in.available() == 0; }
            @Override public boolean isReady() { return true; }
            @Override public void setReadListener(ReadListener listener) { /* 同步读取，无需监听 */ }
        };
    }

    @Override
    public BufferedReader getReader() {
        Charset charset = getCharacterEncoding() == null
                ? StandardCharsets.UTF_8 : Charset.forName(getCharacterEncoding());
        return new BufferedReader(new InputStreamReader(new ByteArrayInputStream(body), charset));
    }

    @Override
    public int getContentLength() {
        return body.length;
    }

    @Override
    public long getContentLengthLong() {
        return body.length;
    }

    private static byte[] readLimited(ServletInputStream in, int limit) throws IOException {
        byte[] buffer = new byte[Math.min(limit, 4096)];
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        int total = 0;
        int n;
        while ((n = in.read(buffer)) != -1) {
            if (total + n > limit) {
                // 静默截断会让验签拿残缺 body 算签名并让下游解析坏 JSON，这里显式拒绝
                throw new IOException("request body exceeds limit " + limit);
            }
            out.write(buffer, 0, n);
            total += n;
        }
        return out.toByteArray();
    }
}
