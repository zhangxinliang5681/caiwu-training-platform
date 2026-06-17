package com.finlab.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * S0 安全配置：无状态 JWT。放行登录/文档；教师专属写操作走 ROLE_TEACHER；其余 /api 须认证。
 * 角色门按路径配置（不耦合业务模块），岗位 RBAC（POST_*）由前端 v-permission + 后续按需在端点加。
 */
@Configuration
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // 放行：登录、OpenAPI 文档、Swagger UI、错误页
                .requestMatchers("/api/auth/**", "/v3/api-docs/**", "/v3/api-docs.yaml",
                        "/swagger-ui/**", "/swagger-ui.html", "/error").permitAll()
                // 教师专属：发布任务 / 设标准答案 / 看全班 / 复核改分
                .requestMatchers(HttpMethod.POST, "/api/training/tasks").hasRole("TEACHER")
                .requestMatchers(HttpMethod.GET, "/api/training/tasks/*/submissions").hasRole("TEACHER")
                .requestMatchers(HttpMethod.POST, "/api/training/student-tasks/*/review").hasRole("TEACHER")
                .requestMatchers(HttpMethod.PUT, "/api/grading/tasks/*/standard").hasRole("TEACHER")
                .requestMatchers(HttpMethod.GET, "/api/grading/tasks/*/standard").hasRole("TEACHER")
                // 教师端（题库/发布/看板/统计）整段教师专属
                .requestMatchers("/api/teaching/**").hasRole("TEACHER")
                // 管理端用户/岗位管理整段管理员专属
                .requestMatchers("/api/iam/users/**").hasRole("ADMIN")
                // 管理端操作审计日志查询整段管理员专属
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                // 其余接口：已认证即可
                .anyRequest().authenticated())
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req, res, ex) -> res.sendError(401, "未认证"))
                .accessDeniedHandler((req, res, ex) -> res.sendError(403, "无权限")))
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
