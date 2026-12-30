package servlet;

import dao.StudentDao;
import dao.UserDao;
import util.PasswordUtil;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Map;

/**
 * 登录: /login  (POST提交用户名密码)
 *
 * G6 整改要点：
 *   1. 口令用 PasswordUtil.verify 校验（PBKDF2 + 随机盐），不再与明文比较；
 *   2. 历史明文口令登录成功后自动就地升级为哈希（惰性迁移，无需停机刷库）；
 *   3. 登录成功重建 Session（changeSessionId），防会话固定攻击。
 */
@WebServlet("/login")
public class LoginServlet extends HttpServlet {

    private final UserDao userDao = new UserDao();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        // GET访问直接显示登录页
        request.getRequestDispatcher("/login.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        String username = request.getParameter("username");
        String password = request.getParameter("password");

        // 基本校验
        if (username == null || username.trim().isEmpty() || password == null || password.isEmpty()) {
            fail(request, response, "用户名和密码不能为空");
            return;
        }

        // 查数据库
        Map<String, Object> user = userDao.findByUsername(username.trim());
        String stored = user == null ? null : String.valueOf(user.get("password"));
        if (user == null || !PasswordUtil.verify(password, stored)) {
            fail(request, response, "用户名或密码错误");
            return;
        }

        int userId = ((Number) user.get("id")).intValue();

        // G6: 旧数据（明文/低强度哈希）在登录成功后就地升级，用户无感
        if (PasswordUtil.needsUpgrade(stored)) {
            userDao.updatePassword(userId, PasswordUtil.hash(password));
        }

        // 防会话固定：登录后换一个 session id，旧 session 数据不沿用
        HttpSession old = request.getSession(false);
        if (old != null) {
            old.invalidate();
        }
        HttpSession session = request.getSession(true);
        session.setAttribute("userId", user.get("id"));
        session.setAttribute("username", user.get("username"));
        session.setAttribute("realName", user.get("real_name"));
        session.setAttribute("role", user.get("role"));

        // 学生额外保存学生id(方便查成绩)
        if ("student".equals(user.get("role"))) {
            Map<String, Object> stu = new StudentDao().findByUserId(userId);
            session.setAttribute("studentId", stu == null ? null : stu.get("id"));
        }

        response.sendRedirect(request.getContextPath() + "/index.jsp");
    }

    private void fail(HttpServletRequest request, HttpServletResponse response, String message)
            throws ServletException, IOException {
        request.setAttribute("error", message);
        request.getRequestDispatcher("/login.jsp").forward(request, response);
    }
}
