package com.finlab.iam;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import com.finlab.iam.dto.AdminUserView;
import com.finlab.iam.dto.CreateUserRequest;
import com.finlab.iam.infra.UserMapper;
import com.finlab.iam.infra.UserPO;
import com.finlab.iam.infra.UserPostMapper;
import com.finlab.iam.infra.UserPostPO;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** 用户与岗位维护（管理端）。分配岗位前强制校验不相容职务分离（白盒，见 {@link IncompatibleDuties}）。 */
@Service
public class UserService {

    private final UserMapper userMapper;
    private final UserPostMapper userPostMapper;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserMapper userMapper, UserPostMapper userPostMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.userPostMapper = userPostMapper;
        this.passwordEncoder = passwordEncoder;
    }

    /** 用户列表（含角色 + 岗位）。 */
    public List<AdminUserView> listUsers() {
        return userMapper.selectList(Wrappers.<UserPO>lambdaQuery().orderByAsc(UserPO::getId)).stream()
                .map(u -> new AdminUserView(u.getId(), u.getUsername(), u.getDisplayName(),
                        u.getRole(), u.getStatus(), postsOf(u.getId())))
                .toList();
    }

    /** 建用户：账号唯一、BCrypt 口令；可选岗位（按职务分离校验）。返回新用户 id。 */
    @Transactional
    public Long createUser(CreateUserRequest req) {
        if (req.username() == null || req.username().isBlank()) {
            throw new BusinessException("USERNAME_REQUIRED", "账号不能为空");
        }
        boolean taken = userMapper.selectCount(Wrappers.<UserPO>lambdaQuery()
                .eq(UserPO::getUsername, req.username())) > 0;
        if (taken) throw new BusinessException("USERNAME_TAKEN", "账号已存在：" + req.username());
        Role.valueOf(req.role()); // 校验角色合法

        Long tenant = CurrentContext.tenantId();
        UserPO u = new UserPO();
        u.setId(nextId());
        u.setTenantId(tenant);
        u.setUsername(req.username().trim());
        u.setPasswordHash(passwordEncoder.encode(req.password() == null ? "finlab123" : req.password()));
        u.setDisplayName(req.displayName() == null ? req.username() : req.displayName());
        u.setRole(req.role());
        u.setStatus("ACTIVE");
        u.setCreatedAt(LocalDateTime.now());
        u.setVersion(0L);
        userMapper.insert(u);

        if (req.posts() != null && !req.posts().isEmpty()) {
            assignPosts(tenant, u.getId(), req.posts().stream().map(Post::valueOf)
                    .collect(java.util.stream.Collectors.toCollection(() -> EnumSet.noneOf(Post.class))));
        }
        return u.getId();
    }

    /** 覆盖式设置用户岗位。先校验不相容职务分离（违反抛 INCOMPATIBLE_DUTIES），通过后替换。 */
    @Transactional
    public void assignPosts(Long tenantId, Long userId, Set<Post> posts) {
        Set<Post> set = posts == null ? EnumSet.noneOf(Post.class) : EnumSet.copyOf(posts.isEmpty() ? EnumSet.noneOf(Post.class) : posts);
        IncompatibleDuties.validate(set);
        userPostMapper.delete(Wrappers.<UserPostPO>lambdaQuery().eq(UserPostPO::getUserId, userId));
        for (Post p : set) {
            UserPostPO po = new UserPostPO();
            po.setTenantId(tenantId);
            po.setUserId(userId);
            po.setPost(p.name());
            userPostMapper.insert(po);
        }
    }

    private List<String> postsOf(Long userId) {
        return userPostMapper.selectList(Wrappers.<UserPostPO>lambdaQuery()
                        .eq(UserPostPO::getUserId, userId)).stream()
                .map(UserPostPO::getPost).toList();
    }

    /** 新用户 id = 现有最大 id + 1（沿用 sys_user 输入型 id，避开种子固定 id）。 */
    private Long nextId() {
        UserPO max = userMapper.selectOne(Wrappers.<UserPO>lambdaQuery()
                .orderByDesc(UserPO::getId).last("limit 1"));
        return (max == null ? 1000L : max.getId()) + 1;
    }
}
