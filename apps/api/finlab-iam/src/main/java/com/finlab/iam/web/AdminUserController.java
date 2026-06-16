package com.finlab.iam.web;

import com.finlab.common.CurrentContext;
import com.finlab.iam.Post;
import com.finlab.iam.UserService;
import com.finlab.iam.dto.AdminUserView;
import com.finlab.iam.dto.AssignPostsRequest;
import com.finlab.iam.dto.CreateUserRequest;
import com.finlab.iam.dto.IdResponse;
import org.springframework.web.bind.annotation.*;

import java.util.EnumSet;
import java.util.List;
import java.util.stream.Collectors;

/** 管理端用户/岗位管理 REST。整段仅 ROLE_ADMIN（见 SecurityConfig）。 */
@RestController
@RequestMapping("/api/iam/users")
public class AdminUserController {

    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    /** 用户列表（含角色 + 岗位）。 */
    @GetMapping
    public List<AdminUserView> list() {
        return userService.listUsers();
    }

    /** 建用户。 */
    @PostMapping
    public IdResponse create(@RequestBody CreateUserRequest req) {
        return new IdResponse(userService.createUser(req));
    }

    /** 分配岗位（覆盖式，校验不相容职务分离；冲突返回 400 INCOMPATIBLE_DUTIES）。 */
    @PutMapping("/{userId}/posts")
    public void assignPosts(@PathVariable Long userId, @RequestBody AssignPostsRequest req) {
        var posts = req.posts() == null ? EnumSet.noneOf(Post.class)
                : req.posts().stream().map(Post::valueOf).collect(Collectors.toCollection(() -> EnumSet.noneOf(Post.class)));
        userService.assignPosts(CurrentContext.tenantId(), userId, posts);
    }
}
