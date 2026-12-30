package servlet;

import dao.CourseDao;
import dao.ScoreDao;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 学生成绩查询: /student/myScore
 * 显示: 各科期中/期末成绩, 总分, 总分排名, 各科单科排名
 * 学生身份只取 session 中的 studentId，不接受 URL 参数（G3 行级权限）。
 */
@WebServlet("/student/myScore")
public class MyScoreServlet extends HttpServlet {

    private final ScoreDao scoreDao = new ScoreDao();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Object sidObj = request.getSession().getAttribute("studentId");
        if (sidObj == null) {
            response.sendRedirect(request.getContextPath() + "/login.jsp");
            return;
        }
        int studentId = ((Number) sidObj).intValue();
        String term = request.getParameter("term");
        if (term == null || term.isEmpty()) term = "2025-2026-1";

        List<Map<String, Object>> scores = scoreDao.myScores(studentId, term);
        double total = scoreDao.totalScore(studentId, term, "期末");
        int rank = scoreDao.totalRank(studentId, term, "期末");

        // 课程名 -> 课程id 映射，方法内局部变量，避免 Servlet 单例共享状态（并发安全）
        Map<String, Object> courseIdMap = new HashMap<>();
        for (Map<String, Object> c : new CourseDao().listSimple()) {
            courseIdMap.put(String.valueOf(c.get("course_name")), c.get("id"));
        }

        // 计算各科期末单科排名, 放入scores对应行
        for (Map<String, Object> s : scores) {
            if ("期末".equals(s.get("exam_type"))) {
                Object id = courseIdMap.get(String.valueOf(s.get("course_name")));
                int courseId = id == null ? -1 : ((Number) id).intValue();
                if (courseId > 0) {
                    s.put("course_rank", scoreDao.courseRank(studentId, courseId, term, "期末"));
                }
            }
        }

        request.setAttribute("scores", scores);
        request.setAttribute("total", total);
        request.setAttribute("rank", rank);
        request.setAttribute("term", term);
        request.getRequestDispatcher("/jsp/student/my_score.jsp").forward(request, response);
    }
}
