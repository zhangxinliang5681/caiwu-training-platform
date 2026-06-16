package com.finlab.iam;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.iam.infra.UserMapper;
import com.finlab.iam.infra.UserPO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 启动时幂等创建演示账号（admin/teacher/student），固定 id 对齐前端 Demo 与 E2E。
 * 口令统一取 finlab.demo-password（BCrypt 存储）。生产应禁用或改口令。
 */
@Component
public class DemoUserSeeder implements CommandLineRunner {

    private static final Long TENANT = 1L;

    private record Demo(Long id, String username, String displayName, Role role, Set<Post> posts) {}

    private final UserMapper userMapper;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final String demoPassword;

    public DemoUserSeeder(UserMapper userMapper, UserService userService, PasswordEncoder passwordEncoder,
                          @Value("${finlab.demo-password:finlab123}") String demoPassword) {
        this.userMapper = userMapper;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.demoPassword = demoPassword;
    }

    @Override
    public void run(String... args) {
        List<Demo> demos = List.of(
                new Demo(1L, "admin", "Demo 管理员", Role.ADMIN, Set.of()),
                new Demo(1001L, "teacher", "Demo 教师", Role.TEACHER, Set.of()),
                new Demo(2023310101L, "student", "Demo 学生", Role.STUDENT, Set.of(Post.PREPARER)));
        for (Demo d : demos) {
            boolean exists = userMapper.selectCount(
                    Wrappers.<UserPO>lambdaQuery().eq(UserPO::getUsername, d.username())) > 0;
            if (exists) continue;
            UserPO u = new UserPO();
            u.setId(d.id());
            u.setTenantId(TENANT);
            u.setUsername(d.username());
            u.setPasswordHash(passwordEncoder.encode(demoPassword));
            u.setDisplayName(d.displayName());
            u.setRole(d.role().name());
            u.setStatus("ACTIVE");
            u.setCreatedAt(LocalDateTime.now());
            u.setVersion(0L);
            userMapper.insert(u);
            userService.assignPosts(TENANT, d.id(), d.posts());
        }
    }
}
