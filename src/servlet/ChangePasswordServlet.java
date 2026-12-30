package servlet;

import dao.UserDao;
import util.PasswordUtil;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;

/**
 * 修改密码: /password (需登录)
 *   GET  -> 修改密码页
 *   POST -> 校验原密码 → 校验强度（≥8 位且非纯数字）→ 写入 PBKDF2 哈希
 */
@WebServlet("/password")
public class ChangePasswordServlet extends HttpServlet {

    private final UserDao userDao = new UserDao();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.getRequestDispatcher("/jsp/password.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession();
        Object uid = session.getAttribute("userId");
        if (!(uid instanceof Number)) {
            response.sendRedirect(request.getContextPath() + "/login.jsp");
            return;
        }
        int userId = ((Number) uid).intValue();
        String oldPassword = request.getParameter("oldPassword");
        String newPassword = request.getParameter("newPassword");
        String confirm = request.getParameter("confirmPassword");

        if (oldPassword == null || oldPassword.isEmpty()
                || newPassword == null || newPassword.isEmpty()) {
            forwardError(request, response, "原密码和新密码都不能为空");
            return;
        }
        if (!newPassword.equals(confirm)) {
            forwardError(request, response, "两次输入的新密码不一致");
            return;
        }
        String strengthError = PasswordUtil.checkStrength(newPassword);
        if (strengthError != null) {
            forwardError(request, response, strengthError);
            return;
        }
        if (newPassword.equals(oldPassword)) {
            forwardError(request, response, "新密码不能与原密码相同");
            return;
        }
        if (!PasswordUtil.verify(oldPassword, userDao.passwordOf(userId))) {
            forwardError(request, response, "原密码不正确");
            return;
        }

        userDao.updatePassword(userId, PasswordUtil.hash(newPassword));
        request.setAttribute("success", "密码已更新，下次登录请使用新密码");
        request.getRequestDispatcher("/jsp/password.jsp").forward(request, response);
    }

    private void forwardError(HttpServletRequest request, HttpServletResponse response, String message)
            throws ServletException, IOException {
        request.setAttribute("error", message);
        request.getRequestDispatcher("/jsp/password.jsp").forward(request, response);
    }
}
