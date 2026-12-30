package servlet;

import dao.ClassDao;
import dao.StudentDao;
import service.StudentService;
import util.DbErrors;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;

/**
 * 学生管理: /admin/student
 *   GET              -> 学生列表页
 *   GET ?action=del&id= -> 删除学生(事务内连带删成绩/账号)
 *   POST             -> 新增(自动建登录账号)或修改
 */
@WebServlet("/admin/student")
public class StudentServlet extends HttpServlet {

    private final StudentDao studentDao = new StudentDao();
    private final ClassDao classDao = new ClassDao();
    private final StudentService studentService = new StudentService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String action = request.getParameter("action");
        if ("del".equals(action)) {
            int id;
            try {
                id = Integer.parseInt(request.getParameter("id"));
            } catch (NumberFormatException e) {
                redirect(response, request, "学生id不合法");
                return;
            }
            try {
                String name = studentService.deleteStudent(id);
                redirect(response, request, name == null
                        ? "学生不存在或已被删除"
                        : "已删除学生“" + name + "”，其成绩与登录账号一并清理");
            } catch (Exception e) {
                redirect(response, request, "删除学生失败：" + DbErrors.rootMessage(e) + "（已回滚）");
            }
            return;
        }

        request.setAttribute("studentList", studentDao.list());
        request.setAttribute("classList", classDao.listSimple());
        request.getRequestDispatcher("/jsp/admin/student_list.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String id = request.getParameter("id");
        String studentNo = request.getParameter("studentNo");
        String name = request.getParameter("name");
        String classIdRaw = request.getParameter("classId");
        if (studentNo == null || studentNo.trim().isEmpty()
                || name == null || name.trim().isEmpty()) {
            redirect(response, request, "学号和姓名不能为空");
            return;
        }
        String no = studentNo.trim();
        String stuName = name.trim();
        if (!no.matches("[A-Za-z0-9]{4,20}")) {
            redirect(response, request, "学号只能是 4~20 位字母或数字");
            return;
        }
        // 边界：name 列为 varchar(50)，超长会在非严格模式下被静默截断，这里先挡住
        if (stuName.length() > 50) {
            redirect(response, request, "姓名过长（最多 50 个字符）");
            return;
        }
        int classId;
        try {
            classId = Integer.parseInt(classIdRaw);
        } catch (NumberFormatException e) {
            redirect(response, request, "请选择所属班级");
            return;
        }
        if (classDao.findById(classId) == null) {
            redirect(response, request, "所属班级不存在");
            return;
        }

        try {
            if (id == null || id.isEmpty()) {
                studentService.createStudent(no, stuName, classId);
                redirect(response, request, "已新增学生“" + stuName + "”，登录账号为学号，初始密码 " + StudentService.DEFAULT_STUDENT_PASSWORD);
            } else {
                studentDao.update(Integer.parseInt(id), no, stuName, classId);
                redirect(response, request, "已保存学生“" + stuName + "”");
            }
        } catch (IllegalStateException e) {
            redirect(response, request, e.getMessage());
        } catch (Exception e) {
            if (DbErrors.isDuplicate(e)) {
                redirect(response, request, "学号 " + no + " 已被占用，请检查后重试");
            } else {
                redirect(response, request, "保存失败：" + DbErrors.rootMessage(e) + "（已回滚）");
            }
        }
    }

    private void redirect(HttpServletResponse response, HttpServletRequest request, String msg) throws IOException {
        response.sendRedirect(request.getContextPath() + "/admin/student?msg=" + URLEncoder.encode(msg, "UTF-8"));
    }
}
