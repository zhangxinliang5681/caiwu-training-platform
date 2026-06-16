package com.finlab.security;

import com.finlab.common.CurrentContext;
import com.finlab.iam.AuthenticatedUser;
import com.finlab.iam.JwtService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 解析 Bearer JWT → 置入 SecurityContext。授权身份：ROLE_{角色} + POST_{岗位}。
 * token 非法/过期则保持未认证（由安全链返回 401），不在此处抛错。
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    public JwtAuthFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest req, @NonNull HttpServletResponse res,
                                    @NonNull FilterChain chain) throws ServletException, IOException {
        String header = req.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                AuthenticatedUser u = jwtService.parse(header.substring(7));
                List<GrantedAuthority> authorities = new ArrayList<>();
                authorities.add(new SimpleGrantedAuthority("ROLE_" + u.role().name()));
                u.posts().forEach(p -> authorities.add(new SimpleGrantedAuthority("POST_" + p.name())));
                var auth = new UsernamePasswordAuthenticationToken(u, null, authorities);
                SecurityContextHolder.getContext().setAuthentication(auth);
                // 同步写入横切上下文（业务服务/控制器据此取租户与当前用户）
                CurrentContext.set(new CurrentContext.Ctx(u.userId(), u.tenantId(), u.role().name(),
                        u.posts().stream().map(Enum::name).toList()));
            } catch (Exception ignored) {
                // 非法/过期 token → 视为未认证
            }
        }
        try {
            chain.doFilter(req, res);
        } finally {
            CurrentContext.clear();  // 防线程复用泄漏
        }
    }
}
