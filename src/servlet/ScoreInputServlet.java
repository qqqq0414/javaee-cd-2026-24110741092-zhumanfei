package servlet;

import dao.ClassDao;
import dao.CourseDao;
import dao.ScoreDao;
import service.AccessControl;
import service.ScoreService;
import util.DbErrors;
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
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 成绩录入/修改: /teacher/scoreInput
 *   GET  -> 筛选表单(班级+课程+学期+考试类型), 选中后列出全班学生成绩
 *   POST -> 批量保存(表单: studentId_xx=成绩)
 *
 * 本轮整改：
 *   G3 行级权限：教师只能操作自己任教的课程 + 自己任班主任的班级；
 *   G4 校验回显：非法成绩逐条说明原因，不再静默跳过；
 *   G2 事务：一次提交的所有成绩在同一个事务里写入，失败整体回滚。
 */
@WebServlet("/teacher/scoreInput")
public class ScoreInputServlet extends HttpServlet {

    private final ClassDao classDao = new ClassDao();
    private final CourseDao courseDao = new CourseDao();
    private final ScoreDao scoreDao = new ScoreDao();
    private final ScoreService scoreService = new ScoreService();
    private final AccessControl access = new AccessControl();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession();
        // 下拉框数据按角色过滤（G3）
        request.setAttribute("classList", access.visibleClasses(session));
        request.setAttribute("courseList", access.visibleCourses(session));

        String classId = request.getParameter("classId");
        String courseId = request.getParameter("courseId");
        String term = ScoreRules.normalizeTerm(request.getParameter("term"));
        String examType = ScoreRules.normalizeExamType(request.getParameter("examType"));
        if (term == null) {
            request.setAttribute("msg", "学期格式应为 2025-2026-1，已按默认学期查询");
            term = ScoreRules.DEFAULT_TERM;
        }
        if (examType == null) {
            request.setAttribute("msg", "考试类型只能是期中或期末，已按期末查询");
            examType = "期末";
        }

        if (classId != null && courseId != null && !classId.isEmpty() && !courseId.isEmpty()) {
            Integer cid = parseInt(classId);
            Integer coid = parseInt(courseId);
            if (cid == null || coid == null) {
                deny(response, request, "班级或课程参数不合法");
                return;
            }
            if (!access.canEditScores(session, cid, coid)) {
                deny(response, request, "该班级或课程不在你的负责范围内，无法查看或录入成绩");
                return;
            }
            request.setAttribute("scoreRows", scoreDao.listByCondition(cid, coid, term, examType));
        }

        request.setAttribute("selClassId", classId == null ? "" : classId);
        request.setAttribute("selCourseId", courseId == null ? "" : courseId);
        request.setAttribute("selTerm", term);
        request.setAttribute("selExamType", examType);
        request.getRequestDispatcher("/jsp/teacher/score_input.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession();
        Integer classId = parseInt(request.getParameter("classId"));
        Integer courseId = parseInt(request.getParameter("courseId"));
        String term = ScoreRules.normalizeTerm(request.getParameter("term"));
        String examType = ScoreRules.normalizeExamType(request.getParameter("examType"));

        if (classId == null || courseId == null) {
            redirect(response, request, null, null, "请先选择班级和课程");
            return;
        }
        if (term == null || examType == null) {
            redirect(response, request, classId, courseId, "学期格式应为 2025-2026-1，考试类型只能是期中或期末");
            return;
        }
        if (!access.canEditScores(session, classId, courseId)) {
            deny(response, request, "该班级或课程不在你的负责范围内，无法保存成绩");
            return;
        }

        // 只允许保存“确实属于该班级”的学生，避免伪造 studentId_xx 越权写入
        Map<Integer, String> studentNoById = new HashMap<>();
        for (Map<String, Object> row : scoreDao.listByCondition(classId, courseId, term, examType)) {
            Object sid = row.get("student_id");
            if (sid instanceof Number) {
                studentNoById.put(((Number) sid).intValue(), String.valueOf(row.get("student_no")));
            }
        }

        List<ScoreService.Entry> entries = new ArrayList<>();
        Enumeration<String> names = request.getParameterNames();
        while (names.hasMoreElements()) {
            String name = names.nextElement();
            if (!name.startsWith("studentId_")) {
                continue;
            }
            Integer studentId = parseInt(name.substring("studentId_".length()));
            if (studentId == null || !studentNoById.containsKey(studentId)) {
                continue;
            }
            entries.add(new ScoreService.Entry(studentId, studentNoById.get(studentId),
                    request.getParameter(name)));
        }

        ScoreService.BatchResult result;
        try {
            result = scoreService.saveBatch(courseId, term, examType, entries);
        } catch (Exception e) {
            redirect(response, request, classId, courseId,
                    "保存失败：" + DbErrors.rootMessage(e) + "（本批成绩已回滚，未写入任何数据）");
            return;
        }

        StringBuilder msg = new StringBuilder(result.summary());
        if (!result.problems.isEmpty()) {
            msg.append("。未保存原因：");
            for (int i = 0; i < Math.min(3, result.problems.size()); i++) {
                if (i > 0) {
                    msg.append("；");
                }
                msg.append(result.problems.get(i));
            }
            if (result.problems.size() > 3) {
                msg.append(" 等 ").append(result.problems.size()).append(" 条");
            }
        }
        redirect(response, request, classId, courseId, msg.toString());
    }

    private void redirect(HttpServletResponse response, HttpServletRequest request,
                          Integer classId, Integer courseId, String msg) throws IOException {
        StringBuilder url = new StringBuilder(request.getContextPath()).append("/teacher/scoreInput?");
        if (classId != null) {
            url.append("classId=").append(classId).append("&");
        }
        if (courseId != null) {
            url.append("courseId=").append(courseId).append("&");
        }
        if (msg != null) {
            url.append("msg=").append(URLEncoder.encode(msg, "UTF-8"));
        }
        response.sendRedirect(url.toString());
    }

    /** 无权限/参数错误的统一提示页（页面渲染统一交给 util/ErrorResponder） */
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
