package com.oj.ojcopilot.utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Date;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class JwtUtil {
    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private long expiration;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /** M-AUTH-1: JWT黑名单改用Redis存储（支持分布式+自动过期），TTL=24h匹配token过期时间 */
    private static final String BLACKLIST_PREFIX = "jwt_blacklist:";
    private static final Duration BLACKLIST_TTL = Duration.ofHours(24);

    public void blacklistToken(String token) {
        if (token != null && !token.isBlank()) {
            try {
                stringRedisTemplate.opsForValue().set(BLACKLIST_PREFIX + token, "1", BLACKLIST_TTL);
            } catch (Exception e) {
                // Redis不可用时回退到内存（单实例兜底）
                blacklistFallback.add(token);
            }
        }
    }

    public boolean isBlacklisted(String token) {
        if (token == null || token.isBlank()) return false;
        try {
            return Boolean.TRUE.equals(stringRedisTemplate.hasKey(BLACKLIST_PREFIX + token));
        } catch (Exception e) {
            return blacklistFallback.contains(token);
        }
    }

    /** Redis不可用时的内存回退（ConcurrentHashMap，单实例仅兜底） */
    private final Set<String> blacklistFallback = ConcurrentHashMap.newKeySet();

    /**
     * 生成 Refresh Token：UUID 存入 Redis，key=refresh:{uuid}，value=username:tokenVersion，TTL=7天
     * tokenVersion 用于强制登出所有设备后使旧 refresh token 失效
     */
    public String generateRefreshToken(String username, int tokenVersion) {
        String uuid = UUID.randomUUID().toString();
        stringRedisTemplate.opsForValue().set("refresh:" + uuid, username + ":" + tokenVersion, Duration.ofDays(7));
        return uuid;
    }

    /**
     * 从 Refresh Token 中提取原始存储数据（"username:tokenVersion"），不做版本校验。
     * 调用方应在获取用户后调用 validateRefreshTokenVersion 校验版本号。
     */
    public String getRefreshTokenData(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) return null;
        return stringRedisTemplate.opsForValue().get("refresh:" + refreshToken);
    }

    /**
     * 校验 refresh token 中的 tokenVersion 是否与当前用户版本匹配。
     * data 格式: "username:tokenVersion"
     */
    public boolean validateRefreshTokenVersion(String data, int currentTokenVersion) {
        if (data == null) return false;
        int colonIdx = data.lastIndexOf(':');
        if (colonIdx < 0) return false;
        try {
            int storedVersion = Integer.parseInt(data.substring(colonIdx + 1));
            return storedVersion == currentTokenVersion;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** 从 refresh token 数据中提取 username */
    public String extractUsernameFromRefreshData(String data) {
        if (data == null) return null;
        int colonIdx = data.lastIndexOf(':');
        if (colonIdx < 0) return null;
        return data.substring(0, colonIdx);
    }

    /**
     * 删除 Refresh Token（刷新或登出时调用）
     */
    public void deleteRefreshToken(String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            stringRedisTemplate.delete("refresh:" + refreshToken);
        }
    }

    private SecretKey getSecretKey(){
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateToken(String username){
        return generateToken(username, 0);
    }

    public String generateToken(String username, int tokenVersion){
        Date now = new Date();
        Date expirationDate = new Date(now.getTime() + expiration);
        return Jwts.builder()
                .subject(username)
                .claim("tokenVersion", tokenVersion)
                .issuedAt(now)
                .expiration(expirationDate)
                .signWith(getSecretKey())
                .compact();
    }

    public String extractUsername(String token){
        Claims claims = parseToken(token);
        return claims != null ? claims.getSubject() : null;
    }

    public int extractTokenVersion(String token){
        Claims claims = parseToken(token);
        if (claims == null) return 0;
        Integer version = claims.get("tokenVersion", Integer.class);
        return version != null ? version : 0;
    }

    private Claims parseToken(String token){
        try {
            return Jwts.parser()
                    .verifyWith(getSecretKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (Exception e) {
            return null;
        }
    }

    /** SHA-256 哈希，用于 API Key 存储（防明文泄露） */
    public static String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) { hex.append(String.format("%02x", b)); }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }
}
