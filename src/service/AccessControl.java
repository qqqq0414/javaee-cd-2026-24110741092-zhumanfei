package service;

import dao.ClassDao;
import dao.CourseDao;
import dao.StudentDao;

import javax.servlet.http.HttpSession;
import java.util.List;
import java.util.Map;

/**
 * 行级权限控制（G3 整改）
 *
 * 规则（admin 除外）：
 *   教师的数据范围 = 自己任教的课程（course.teacher_id）× 自己任班主任的班级（class_info.teacher_id）；
 *   学生只能访问本人数据（session 中的 studentId）。
 * 角色级过滤由 LoginFilter 负责，这里只做“这一条记录是不是你的”的判断。
 */
public class AccessControl {

    private final ClassDao classDao = new ClassDao();
    private final CourseDao courseDao = new CourseDao();
    private final StudentDao studentDao = new StudentDao();

    public static boolean isAdmin(HttpSession session) {
        return session != null && "admin".equals(session.getAttribute("role"));
    }

    public static boolean isTeacher(HttpSession session) {
        return session != null && "teacher".equals(session.getAttribute("role"));
    }

    public static boolean isStudent(HttpSession session) {
        return session != null && "student".equals(session.getAttribute("role"));
    }

    /** 当前登录用户id，未登录返回 null */
    public static Integer userId(HttpSession session) {
        Object id = session == null ? null : session.getAttribute("userId");
        return id instanceof Number ? ((Number) id).intValue() : null;
    }

    /** 当前登录学生对应的 student.id，非学生返回 null */
    public static Integer studentId(HttpSession session) {
        Object id = session == null ? null : session.getAttribute("studentId");
        return id instanceof Number ? ((Number) id).intValue() : null;
    }

    /** 是否可访问该班级（admin 全部；教师仅自己的班；学生不允许） */
    public boolean canAccessClass(HttpSession session, Integer classId) {
        if (classId == null) {
            return false;
        }
        if (isAdmin(session)) {
            return true;
        }
        if (!isTeacher(session)) {
            return false;
        }
        Integer teacherId = classDao.teacherIdOf(classId);
        Integer uid = userId(session);
        return teacherId != null && teacherId.equals(uid);
    }

    /** 是否可访问该课程（admin 全部；教师仅自己的课） */
    public boolean canAccessCourse(HttpSession session, Integer courseId) {
        if (courseId == null) {
            return false;
        }
        if (isAdmin(session)) {
            return true;
        }
        if (!isTeacher(session)) {
            return false;
        }
        Integer teacherId = courseDao.teacherIdOf(courseId);
        Integer uid = userId(session);
        return teacherId != null && teacherId.equals(uid);
    }

    /** 教师是否可以对“某班级 + 某课程”录入成绩：两个维度都要在本人范围内 */
    public boolean canEditScores(HttpSession session, Integer classId, Integer courseId) {
        return canAccessClass(session, classId) && canAccessCourse(session, courseId);
    }

    /** 班级下拉数据：admin 全部，教师仅自己的班 */
    public List<Map<String, Object>> visibleClasses(HttpSession session) {
        if (isAdmin(session)) {
            return classDao.listSimple();
        }
        Integer uid = userId(session);
        return uid == null ? java.util.Collections.<Map<String, Object>>emptyList() : classDao.listSimpleByTeacher(uid);
    }

    /** 课程下拉数据：admin 全部，教师仅自己的课 */
    public List<Map<String, Object>> visibleCourses(HttpSession session) {
        if (isAdmin(session)) {
            return courseDao.listSimple();
        }
        Integer uid = userId(session);
        return uid == null ? java.util.Collections.<Map<String, Object>>emptyList() : courseDao.listSimpleByTeacher(uid);
    }

    /** 该学生是否在本人班级内（Excel 导入逐行校验用） */
    public boolean canAccessStudent(HttpSession session, int studentId) {
        if (isAdmin(session)) {
            return true;
        }
        if (!isTeacher(session)) {
            return false;
        }
        Integer teacherId = studentDao.teacherIdOfStudent(studentId);
        Integer uid = userId(session);
        return teacherId != null && teacherId.equals(uid);
    }
}
