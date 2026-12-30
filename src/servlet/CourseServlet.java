package servlet;

import dao.CourseDao;
import dao.UserDao;
import service.CourseService;
import util.DbErrors;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;

/**
 * 课程管理: /admin/course
 *   GET             -> 课程列表页
 *   GET ?action=del&id= -> 删除课程(事务内先清成绩再删课程)
 *   POST            -> 新增或修改
 */
@WebServlet("/admin/course")
public class CourseServlet extends HttpServlet {

    private final CourseDao courseDao = new CourseDao();
    private final UserDao userDao = new UserDao();
    private final CourseService courseService = new CourseService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String action = request.getParameter("action");
        if ("del".equals(action)) {
            int id;
            try {
                id = Integer.parseInt(request.getParameter("id"));
            } catch (NumberFormatException e) {
                redirect(response, request, "课程id不合法");
                return;
            }
            try {
                CourseService.DeleteResult result = courseService.deleteCourse(id);
                String msg = result.found()
                        ? "已删除课程“" + result.courseName + "”，连带清理 " + result.scoreCount + " 条成绩"
                        : "课程不存在或已被删除";
                redirect(response, request, msg);
            } catch (Exception e) {
                redirect(response, request, "删除课程失败：" + DbErrors.rootMessage(e) + "（已回滚）");
            }
            return;
        }
        request.setAttribute("courseList", courseDao.list());
        request.setAttribute("teacherList", userDao.listTeachers());
        request.getRequestDispatcher("/jsp/admin/course_list.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String id = request.getParameter("id");
        String courseName = request.getParameter("courseName");
        String teacherId = request.getParameter("teacherId");
        if (courseName == null || courseName.trim().isEmpty()) {
            redirect(response, request, "课程名称不能为空");
            return;
        }
        String name = courseName.trim();
        if (name.length() > 50) {
            redirect(response, request, "课程名称过长（最多 50 个字符）");
            return;
        }
        Integer tid;
        try {
            tid = (teacherId == null || teacherId.isEmpty()) ? null : Integer.parseInt(teacherId);
        } catch (NumberFormatException e) {
            redirect(response, request, "授课教师选择不合法");
            return;
        }

        try {
            if (id == null || id.isEmpty()) {
                courseDao.add(name, tid);
                redirect(response, request, "已新增课程“" + name + "”");
            } else {
                courseDao.update(Integer.parseInt(id), name, tid);
                redirect(response, request, "已保存课程“" + name + "”");
            }
        } catch (RuntimeException e) {
            if (DbErrors.isDuplicate(e)) {
                redirect(response, request, "课程“" + name + "”已存在，请换一个名称");
            } else {
                redirect(response, request, "保存失败：" + DbErrors.rootMessage(e));
            }
        }
    }

    private void redirect(HttpServletResponse response, HttpServletRequest request, String msg) throws IOException {
        response.sendRedirect(request.getContextPath() + "/admin/course?msg=" + URLEncoder.encode(msg, "UTF-8"));
    }
}
