package servlet;

import dao.ClassDao;
import dao.UserDao;
import service.ClassService;
import util.DbErrors;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;

/**
 * 班级管理: /admin/class
 *   GET             -> 班级列表页
 *   GET ?action=del&id= -> 删除班级(事务内连带删学生/成绩/账号)
 *   POST            -> 新增或修改
 */
@WebServlet("/admin/class")
public class ClassServlet extends HttpServlet {

    private final ClassDao classDao = new ClassDao();
    private final UserDao userDao = new UserDao();
    private final ClassService classService = new ClassService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String action = request.getParameter("action");
        if ("del".equals(action)) {
            int id;
            try {
                id = Integer.parseInt(request.getParameter("id"));
            } catch (NumberFormatException e) {
                redirect(response, request, "班级id不合法");
                return;
            }
            try {
                ClassService.DeleteResult result = classService.deleteClass(id);
                String msg = result.found()
                        ? "已删除班级“" + result.className + "”，连同 " + result.studentCount + " 名学生及其成绩、账号"
                        : "班级不存在或已被删除";
                redirect(response, request, msg);
            } catch (Exception e) {
                redirect(response, request, "删除班级失败：" + DbErrors.rootMessage(e) + "（已回滚）");
            }
            return;
        }

        // 列表页: 班级列表 + 教师下拉
        request.setAttribute("classList", classDao.list());
        request.setAttribute("teacherList", userDao.listTeachers());
        request.getRequestDispatcher("/jsp/admin/class_list.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        String id = request.getParameter("id");
        String className = request.getParameter("className");
        String teacherId = request.getParameter("teacherId");
        if (className == null || className.trim().isEmpty()) {
            redirect(response, request, "班级名称不能为空");
            return;
        }
        String name = className.trim();
        if (name.length() > 50) {
            redirect(response, request, "班级名称过长（最多 50 个字符）");
            return;
        }
        Integer tid;
        try {
            tid = (teacherId == null || teacherId.isEmpty()) ? null : Integer.parseInt(teacherId);
        } catch (NumberFormatException e) {
            redirect(response, request, "班主任选择不合法");
            return;
        }

        try {
            if (id == null || id.isEmpty()) {
                classDao.add(name, tid);            // 新增
                redirect(response, request, "已新增班级“" + name + "”");
            } else {
                classDao.update(Integer.parseInt(id), name, tid);  // 修改
                redirect(response, request, "已保存班级“" + name + "”");
            }
        } catch (RuntimeException e) {
            // G1: 唯一约束冲突给出可读提示，而不是 500
            if (DbErrors.isDuplicate(e)) {
                redirect(response, request, "班级“" + name + "”已存在，请换一个名称");
            } else {
                redirect(response, request, "保存失败：" + DbErrors.rootMessage(e));
            }
        }
    }

    private void redirect(HttpServletResponse response, HttpServletRequest request, String msg) throws IOException {
        response.sendRedirect(request.getContextPath() + "/admin/class?msg=" + URLEncoder.encode(msg, "UTF-8"));
    }
}
