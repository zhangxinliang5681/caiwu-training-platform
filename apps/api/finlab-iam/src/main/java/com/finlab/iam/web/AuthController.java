package com.finlab.iam.web;

import com.finlab.common.BusinessException;
import com.finlab.iam.AuthService;
import com.finlab.iam.AuthenticatedUser;
import com.finlab.iam.dto.LoginRequest;
import com.finlab.iam.dto.LoginResponse;
import com.finlab.iam.dto.UserView;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** 认证 REST：登录换 JWT、查当前用户。/api/auth/** 在 SecurityConfig 中放行。 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** 登录，返回 JWT + 用户信息。 */
    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest req) {
        return authService.login(req.username(), req.password());
    }

    /** 当前登录用户（前端刷新会话用）。 */
    @GetMapping("/me")
    public UserView me(@AuthenticationPrincipal AuthenticatedUser user) {
        if (user == null) throw new BusinessException("AUTH_REQUIRED", "未认证");
        return authService.toView(user);
    }
}
