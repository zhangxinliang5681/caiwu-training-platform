package com.finlab.iam;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.common.BusinessException;
import com.finlab.iam.dto.LoginResponse;
import com.finlab.iam.dto.UserView;
import com.finlab.iam.infra.UserMapper;
import com.finlab.iam.infra.UserPO;
import com.finlab.iam.infra.UserPostMapper;
import com.finlab.iam.infra.UserPostPO;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

/** 认证：用户名口令校验 → 签发 JWT；以及由 JWT 主体构造用户视图。 */
@Service
public class AuthService {

    private final UserMapper userMapper;
    private final UserPostMapper userPostMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserMapper userMapper, UserPostMapper userPostMapper,
                       PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userMapper = userMapper;
        this.userPostMapper = userPostMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    /** 登录：校验口令 → 加载岗位 → 签发 token。失败统一抛 AUTH_BAD_CREDENTIALS（不泄露用户是否存在）。 */
    public LoginResponse login(String username, String rawPassword) {
        UserPO u = userMapper.selectOne(Wrappers.<UserPO>lambdaQuery().eq(UserPO::getUsername, username));
        if (u == null || !"ACTIVE".equals(u.getStatus())
                || rawPassword == null || !passwordEncoder.matches(rawPassword, u.getPasswordHash())) {
            throw new BusinessException("AUTH_BAD_CREDENTIALS", "用户名或密码错误");
        }
        AuthenticatedUser au = toAuthenticated(u, loadPosts(u.getId()));
        return new LoginResponse(jwtService.issue(au), toView(au));
    }

    /** 由认证主体构造用户视图（/me，无需查库）。 */
    public UserView toView(AuthenticatedUser u) {
        return new UserView(u.userId(), u.username(), u.displayName(), u.role().name(),
                u.posts().stream().map(Post::name).toList(), u.tenantId());
    }

    private AuthenticatedUser toAuthenticated(UserPO u, List<Post> posts) {
        return new AuthenticatedUser(u.getId(), u.getTenantId(), u.getUsername(),
                u.getDisplayName(), Role.valueOf(u.getRole()), posts);
    }

    private List<Post> loadPosts(Long userId) {
        return userPostMapper.selectList(Wrappers.<UserPostPO>lambdaQuery()
                        .eq(UserPostPO::getUserId, userId)).stream()
                .map(p -> Post.valueOf(p.getPost())).toList();
    }
}
