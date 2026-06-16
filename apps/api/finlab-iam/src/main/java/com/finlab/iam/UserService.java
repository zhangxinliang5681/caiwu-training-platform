package com.finlab.iam;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.iam.infra.UserPostMapper;
import com.finlab.iam.infra.UserPostPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.Set;

/** 用户岗位维护：分配岗位前强制校验不相容职务分离（白盒，见 {@link IncompatibleDuties}）。 */
@Service
public class UserService {

    private final UserPostMapper userPostMapper;

    public UserService(UserPostMapper userPostMapper) {
        this.userPostMapper = userPostMapper;
    }

    /**
     * 覆盖式设置用户岗位。先校验不相容职务分离（违反抛 INCOMPATIBLE_DUTIES），通过后替换。
     */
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
}
