package com.finlab.teaching.web;

import com.finlab.accounting.api.dto.IdResponse;
import com.finlab.teaching.CourseService;
import com.finlab.teaching.dto.CourseRequest;
import com.finlab.teaching.dto.CourseView;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 课程管理 REST（教学组织）。整段仅 ROLE_ADMIN（见 SecurityConfig /api/admin/**）。 */
@RestController
@RequestMapping("/api/admin/courses")
public class CourseController {

    private final CourseService courseService;

    public CourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    /** 课程列表（当前租户，未软删）。 */
    @GetMapping
    public List<CourseView> list() {
        return courseService.listCourses();
    }

    /** 新建课程。 */
    @PostMapping
    public IdResponse create(@RequestBody CourseRequest req) {
        return new IdResponse(courseService.createCourse(req));
    }

    /** 修改课程。 */
    @PutMapping("/{id}")
    public void update(@PathVariable Long id, @RequestBody CourseRequest req) {
        courseService.updateCourse(id, req);
    }

    /** 删除课程（软删）。 */
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        courseService.deleteCourse(id);
    }
}
