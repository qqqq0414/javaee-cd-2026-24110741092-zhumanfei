package servlet;

import dao.StatDao;
import service.AccessControl;
import util.ErrorCode;
import util.ErrorResponder;
import util.ScoreRules;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 成绩预警: /teacher/warn
 * 可筛: 班级 / 课程 / 学期 / 预警分数线(默认60)
 *
 * G3：只统计本人负责的班级与课程；
 * G5：缺考（score 为 NULL）不计入预警名单，页面已注明该口径，避免“没考试”被当成“考差”。
 */
@WebServlet("/teacher/warn")
public class WarnServlet extends HttpServlet {

    private final StatDao statDao = new StatDao();
    private final AccessControl access = new AccessControl();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession();
        List<Map<String, Object>> classList = access.visibleClasses(session);
        List<Map<String, Object>> courseList = access.visibleCourses(session);
        request.setAttribute("classList", classList);
        request.setAttribute("courseList", courseList);

        String classId = request.getParameter("classId");
        String courseId = request.getParameter("courseId");
        String term = ScoreRules.normalizeTerm(request.getParameter("term"));
        String line = request.getParameter("line");
        if (term == null) term = ScoreRules.DEFAULT_TERM;

        double warnLine = 60.0;
        if (line != null && !line.isEmpty()) {
            try {
                warnLine = Double.parseDouble(line.trim());
            } catch (NumberFormatException ignored) {
                request.setAttribute("msg", "预警线不是数字，已按 60 分统计");
            }
        }
        if (warnLine < 0 || warnLine > 100) {
            warnLine = 60.0;
            request.setAttribute("msg", "预警线应在 0~100 之间，已按 60 分统计");
        }

        Integer cid = parseInt(classId);
        Integer coid = parseInt(courseId);
        if (classId != null && !classId.isEmpty() && cid == null) {
            deny(response, request, "班级参数不合法");
            return;
        }
        if (courseId != null && !courseId.isEmpty() && coid == null) {
            deny(response, request, "课程参数不合法");
            return;
        }
        // G3: 选中的班级/课程必须在本人范围内
        if (cid != null && !access.canAccessClass(session, cid)) {
            deny(response, request, "该班级不在你的负责范围内，无法查看预警名单");
            return;
        }
        if (coid != null && !access.canAccessCourse(session, coid)) {
            deny(response, request, "该课程不在你的负责范围内，无法查看预警名单");
            return;
        }

        // 教师即使不筛选，也只统计本人班主任的班级 / 本人任教的课程（G3：默认也不越权）
        Integer scopeTeacherId = AccessControl.isAdmin(session) ? null : AccessControl.userId(session);
        List<Map<String, Object>> warnList = statDao.warnList(cid, coid, term, warnLine, scopeTeacherId);

        request.setAttribute("warnList", warnList);
        request.setAttribute("selClassId", classId == null ? "" : classId);
        request.setAttribute("selCourseId", courseId == null ? "" : courseId);
        request.setAttribute("selTerm", term);
        request.setAttribute("warnLine", warnLine);
        request.getRequestDispatcher("/jsp/teacher/warn.jsp").forward(request, response);
    }

    private void deny(HttpServletResponse response, HttpServletRequest request, String message)
            throws IOException {
        ErrorResponder.page(response, request, ErrorCode.FORBIDDEN, message);
    }

    private Integer parseInt(String s) {
        if (s == null || s.trim().isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
