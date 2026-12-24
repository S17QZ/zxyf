package com.zxyf.management.security;

/**
 * JWT 载荷：id、username、exp（秒级时间戳），与接口文档样例保持一致。
 */
public record JwtPayload(Long id, String username, long expiresAt) {
}
