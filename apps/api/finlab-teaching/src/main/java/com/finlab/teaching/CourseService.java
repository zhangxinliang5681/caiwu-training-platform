package com.finlab.teaching;

import com.finlab.teaching.dto.CourseRequest;
import com.finlab.teaching.dto.CourseView;

import java.util.List;

/** 课程管理（教学组织）：管理员 CRUD。租户隔离取自 CurrentContext。 */
public interface CourseService {

    /** 当前租户课程列表（未软删），按创建时间倒序。 */
    List<CourseView> listCourses();

    /** 新建课程，返回 id（code 在租户内唯一）。 */
    Long createCourse(CourseRequest req);

    /** 修改课程（须存在且属当前租户）。 */
    void updateCourse(Long id, CourseRequest req);

    /** 软删课程（置 deleted_at）。 */
    void deleteCourse(Long id);
}
