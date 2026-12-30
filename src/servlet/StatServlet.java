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
import java.util.Map;

/**
 * 统计: /teacher/stat
 * 选 班级+课程+学期+考试类型 -> 平均分/及格率/最高最低/分数段分布
 * G3：班级与课程都必须在本人的负责范围内，下拉也只列本人数据。
 */
@WebServlet("/teacher/stat")
public class StatServlet extends HttpServlet {

    private final StatDao statDao = new StatDao();
    private final AccessControl access = new AccessControl();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession();
        request.setAttribute("classList", access.visibleClasses(session));
        request.setAttribute("courseList", access.visibleCourses(session));

        String classId = request.getParameter("classId");
        String courseId = request.getParameter("courseId");
        String term = ScoreRules.normalizeTerm(request.getParameter("term"));
        String examType = ScoreRules.normalizeExamType(request.getParameter("examType"));
        if (term == null) term = ScoreRules.DEFAULT_TERM;
        if (examType == null) examType = "期末";

        if (classId != null && courseId != null && !classId.isEmpty() && !courseId.isEmpty()) {
            Integer cid = parseInt(classId);
            Integer coid = parseInt(courseId);
            if (cid == null || coid == null) {
                deny(response, request, "班级或课程参数不合法");
                return;
            }
            if (!access.canEditScores(session, cid, coid)) {
                deny(response, request, "该班级或课程不在你的负责范围内，无法查看统计");
                return;
            }
            Map<String, Object> stat = statDao.courseStat(cid, coid, term, examType);
            request.setAttribute("stat", stat);
        }

        request.setAttribute("selClassId", classId == null ? "" : classId);
        request.setAttribute("selCourseId", courseId == null ? "" : courseId);
        request.setAttribute("selTerm", term);
        request.setAttribute("selExamType", examType);
        request.getRequestDispatcher("/jsp/teacher/stat.jsp").forward(request, response);
    }

    private void deny(HttpServletResponse response, HttpServletRequest request, String message)
            throws IOException {
        ErrorResponder.page(response, request, ErrorCode.FORBIDDEN, message);
    }

    private Integer parseInt(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return null;
        }
    }
}
