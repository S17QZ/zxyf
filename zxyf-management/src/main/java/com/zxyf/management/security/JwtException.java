package com.zxyf.management.security;

/**
 * JWT 缺失、非法、签名不匹配或已过期时抛出。
 */
public class JwtException extends RuntimeException {

    public JwtException(String message) {
        super(message);
    }

    public JwtException(String message, Throwable cause) {
        super(message, cause);
    }
}
