package com.finlab.teaching;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import com.finlab.teaching.dto.CourseRequest;
import com.finlab.teaching.dto.CourseView;
import com.finlab.teaching.infra.CourseMapper;
import com.finlab.teaching.infra.CoursePO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** 课程管理实现。租户隔离 + 软删 + code 租户内唯一。 */
@Service
public class CourseServiceImpl implements CourseService {

    private final CourseMapper courseMapper;

    public CourseServiceImpl(CourseMapper courseMapper) {
        this.courseMapper = courseMapper;
    }

    @Override
    public List<CourseView> listCourses() {
        Long tenantId = CurrentContext.tenantId();
        return courseMapper.selectList(Wrappers.<CoursePO>lambdaQuery()
                        .eq(CoursePO::getTenantId, tenantId)
                        .isNull(CoursePO::getDeletedAt)
                        .orderByDesc(CoursePO::getCreatedAt)).stream()
                .map(CourseServiceImpl::toView)
                .toList();
    }

    @Override
    @Transactional
    public Long createCourse(CourseRequest req) {
        Long tenantId = CurrentContext.tenantId();
        validate(req);
        requireUniqueCode(tenantId, req.code().trim(), null);
        CoursePO po = new CoursePO();
        po.setTenantId(tenantId);
        apply(po, req);
        po.setCreatedBy(currentUser());
        po.setCreatedAt(LocalDateTime.now());
        po.setVersion(0L);
        courseMapper.insert(po);
        return po.getId();
    }

    @Override
    @Transactional
    public void updateCourse(Long id, CourseRequest req) {
        Long tenantId = CurrentContext.tenantId();
        validate(req);
        CoursePO po = requireOwned(tenantId, id);
        requireUniqueCode(tenantId, req.code().trim(), id);
        apply(po, req);
        po.setUpdatedBy(currentUser());
        po.setUpdatedAt(LocalDateTime.now());
        courseMapper.updateById(po);
    }

    @Override
    @Transactional
    public void deleteCourse(Long id) {
        CoursePO po = requireOwned(CurrentContext.tenantId(), id);
        po.setDeletedAt(LocalDateTime.now());
        po.setUpdatedBy(currentUser());
        courseMapper.updateById(po);
    }

    // —— helpers ——

    private static void validate(CourseRequest req) {
        if (req.code() == null || req.code().isBlank()) throw new BusinessException("COURSE_CODE_REQUIRED", "课程编号必填");
        if (req.name() == null || req.name().isBlank()) throw new BusinessException("COURSE_NAME_REQUIRED", "课程名称必填");
    }

    private void requireUniqueCode(Long tenantId, String code, Long excludeId) {
        CoursePO dup = courseMapper.selectOne(Wrappers.<CoursePO>lambdaQuery()
                .eq(CoursePO::getTenantId, tenantId)
                .eq(CoursePO::getCode, code)
                .isNull(CoursePO::getDeletedAt)
                .ne(excludeId != null, CoursePO::getId, excludeId)
                .last("limit 1"));
        if (dup != null) throw new BusinessException("COURSE_CODE_DUPLICATE", "课程编号已存在：" + code);
    }

    private CoursePO requireOwned(Long tenantId, Long id) {
        CoursePO po = courseMapper.selectById(id);
        if (po == null || po.getDeletedAt() != null || !tenantId.equals(po.getTenantId())) {
            throw new BusinessException("COURSE_NOT_FOUND", "课程不存在：" + id);
        }
        return po;
    }

    private static void apply(CoursePO po, CourseRequest req) {
        po.setCode(req.code().trim());
        po.setName(req.name().trim());
        po.setTerm(req.term());
        po.setTeacherName(req.teacherName());
        po.setStudentClass(req.studentClass());
        po.setDescription(req.description());
        po.setStatus(req.status() == null || req.status().isBlank() ? "ACTIVE" : req.status());
    }

    private static String currentUser() {
        Long uid = CurrentContext.userId();
        return uid == null ? null : String.valueOf(uid);
    }

    private static CourseView toView(CoursePO p) {
        return new CourseView(p.getId(), p.getCode(), p.getName(), p.getTerm(), p.getTeacherName(),
                p.getStudentClass(), p.getDescription(), p.getStatus(), p.getCreatedAt());
    }
}
