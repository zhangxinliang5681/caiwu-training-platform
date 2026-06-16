package com.finlab.iam;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;

/** JWT 签发与校验（HS256）。密钥取自 finlab.jwt.secret（生产用环境变量覆盖）。 */
@Service
public class JwtService {

    private final SecretKey key;
    private final long ttlMinutes;

    public JwtService(@Value("${finlab.jwt.secret}") String secret,
                      @Value("${finlab.jwt.ttl-minutes:480}") long ttlMinutes) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.ttlMinutes = ttlMinutes;
    }

    /** 为认证用户签发 token。 */
    public String issue(AuthenticatedUser u) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(u.userId()))
                .claim("tenantId", u.tenantId())
                .claim("username", u.username())
                .claim("displayName", u.displayName())
                .claim("role", u.role().name())
                .claim("posts", u.posts().stream().map(Post::name).toList())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttlMinutes, ChronoUnit.MINUTES)))
                .signWith(key)
                .compact();
    }

    /** 校验并解析 token 为认证用户；非法/过期抛 JwtException（由过滤器转 401）。 */
    @SuppressWarnings("unchecked")
    public AuthenticatedUser parse(String token) {
        Claims c = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        List<String> postNames = c.get("posts", List.class);
        List<Post> posts = postNames == null ? List.of() : postNames.stream().map(Post::valueOf).toList();
        return new AuthenticatedUser(
                Long.valueOf(c.getSubject()),
                c.get("tenantId", Number.class).longValue(),
                c.get("username", String.class),
                c.get("displayName", String.class),
                Role.valueOf(c.get("role", String.class)),
                posts);
    }
}
