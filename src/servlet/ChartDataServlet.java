package servlet;

import dao.ScoreDao;
import dao.StatDao;
import service.AccessControl;
import util.ErrorCode;
import util.ErrorResponder;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 图表数据接口: /chartData?type=xxx
 * 返回JSON, 供JSP里的ECharts使用 (手写JSON, 无需额外jar)
 *   type=classAvg 各班级平均分柱状图
 *   type=passBar  各班级及格/不及格人数柱状图
 *   type=dist     分数段分布饼图
 *   type=trend    个人单科期中->期末折线
 *   type=radar    个人各科期末雷达图
 *
 * G3：本接口不在 /teacher 或 /student 前缀下，必须自己按角色做行级校验，
 *      学生只能用本人 studentId，教师只能查自己课程/班级的数据。
 */
@WebServlet("/chartData")
public class ChartDataServlet extends HttpServlet {

    private final StatDao statDao = new StatDao();
    private final ScoreDao scoreDao = new ScoreDao();
    private final AccessControl access = new AccessControl();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        HttpSession session = request.getSession();

        String type = request.getParameter("type");
        String term = request.getParameter("term");
        String examType = request.getParameter("examType");
        if (term == null || term.isEmpty()) term = "2025-2026-1";
        if (examType == null || examType.isEmpty()) examType = "期末";

        String json;
        switch (type == null ? "" : type) {
            case "classAvg": {
                Integer courseId = parseInt(request.getParameter("courseId"));
                if (!access.canAccessCourse(session, courseId)) {
                    forbidden(response, "该课程不在你的负责范围内");
                    return;
                }
                List<Map<String, Object>> list = statDao.classAvgByCourse(courseId, term, examType);
                json = toNameValueArray(list, "class_name", "avg_score");
                break;
            }
            case "passBar": {
                Integer courseId = parseInt(request.getParameter("courseId"));
                if (!access.canAccessCourse(session, courseId)) {
                    forbidden(response, "该课程不在你的负责范围内");
                    return;
                }
                List<Map<String, Object>> list = statDao.classPassByCourse(courseId, term, examType);
                json = toPassArray(list);
                break;
            }
            case "dist": {
                Integer classId = parseInt(request.getParameter("classId"));
                Integer courseId = parseInt(request.getParameter("courseId"));
                if (!access.canEditScores(session, classId, courseId)) {
                    forbidden(response, "该班级或课程不在你的负责范围内");
                    return;
                }
                Map<String, Object> stat = statDao.courseStat(classId, courseId, term, examType);
                if (stat == null) stat = new java.util.HashMap<>();
                json = "["
                        + "{\"name\":\"优秀(90+)\",\"value\":" + nvl(stat.get("s_excellent")) + "},"
                        + "{\"name\":\"良好(80-89)\",\"value\":" + nvl(stat.get("s_good")) + "},"
                        + "{\"name\":\"中等(70-79)\",\"value\":" + nvl(stat.get("s_medium")) + "},"
                        + "{\"name\":\"及格(60-69)\",\"value\":" + nvl(stat.get("s_pass")) + "},"
                        + "{\"name\":\"不及格(<60)\",\"value\":" + nvl(stat.get("s_fail")) + "}]";
                break;
            }
            case "trend":
            case "radar": {
                Integer studentId = resolveStudentId(request, session);
                if (studentId == null) {
                    forbidden(response, "只能查看本人或本人班级学生的成绩");
                    return;
                }
                if ("trend".equals(type)) {
                    Integer courseId = parseInt(request.getParameter("courseId"));
                    // 学生查自己的走势不需要课程归属校验；教师查学生时必须是自己任教的课程
                    if (courseId == null
                            || (!AccessControl.isStudent(session) && !access.canAccessCourse(session, courseId))) {
                        forbidden(response, "该课程不在你的负责范围内");
                        return;
                    }
                    List<Map<String, Object>> list = scoreDao.trendByCourse(studentId, courseId, term);
                    json = toNameValueArray(list, "exam_type", "score");
                } else {
                    List<Map<String, Object>> list = scoreDao.finalScores(studentId, term);
                    json = toNameValueArray(list, "course_name", "score");
                }
                break;
            }
            default:
                json = "[]";
        }
        response.getWriter().write(json);
    }

    /** 学生强制本人；教师需该学生在本人的班级内；管理员不限 */
    private Integer resolveStudentId(HttpServletRequest request, HttpSession session) {
        Integer paramId = parseInt(request.getParameter("studentId"));
        if (AccessControl.isStudent(session)) {
            return AccessControl.studentId(session);
        }
        if (AccessControl.isAdmin(session)) {
            return paramId;
        }
        if (paramId != null && access.canAccessStudent(session, paramId)) {
            return paramId;
        }
        return null;
    }

    private void forbidden(HttpServletResponse response, String reason) throws IOException {
        // 统一 JSON 错误结构（含错误码），见 util/ErrorResponder
        ErrorResponder.json(response, ErrorCode.FORBIDDEN, reason);
    }

    // 转成 [{name:xxx,value:xxx}, ...]
    private String toNameValueArray(List<Map<String, Object>> list, String nameKey, String valueKey) {
        StringBuilder sb = new StringBuilder("[");
        for (Map<String, Object> row : list) {
            sb.append("{\"name\":\"").append(escape(row.get(nameKey)))
              .append("\",\"value\":").append(row.get(valueKey)).append("},");
        }
        if (sb.length() > 1) sb.setLength(sb.length() - 1);   // 去掉末尾逗号
        return sb.append("]").toString();
    }

    // 转成 [{name:xxx, pass:xxx, fail:xxx}, ...]
    private String toPassArray(List<Map<String, Object>> list) {
        StringBuilder sb = new StringBuilder("[");
        for (Map<String, Object> row : list) {
            sb.append("{\"name\":\"").append(escape(row.get("class_name")))
              .append("\",\"pass\":").append(nvl(row.get("pass_cnt")))
              .append(",\"fail\":").append(nvl(row.get("fail_cnt"))).append("},");
        }
        if (sb.length() > 1) sb.setLength(sb.length() - 1);
        return sb.append("]").toString();
    }

    /** 名称转义，避免课程名里的引号破坏 JSON */
    private String escape(Object o) {
        if (o == null) {
            return "";
        }
        return String.valueOf(o).replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private long nvl(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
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
