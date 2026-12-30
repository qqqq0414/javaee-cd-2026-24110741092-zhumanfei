package servlet;

import dao.ScoreDao;
import dao.StudentDao;
import service.AccessControl;
import service.ScoreService;
import util.DbErrors;
import util.ErrorCode;
import util.ErrorResponder;
import util.ExcelUtil;
import util.ScoreRules;

import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import javax.servlet.http.Part;
import java.io.IOException;
import java.net.URLEncoder;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Excel导入导出
 *   /teacher/export?classId=&courseId=&term=&examType=  导出成绩表xls
 *   /teacher/import  (POST multipart)                    上传xls批量导入
 *
 * 本轮整改：
 *   G3 行级权限：导出/导入都要求课程在本人负责范围，导入逐行校验学生在本人班级；
 *   G2 事务：导入的所有行在一个事务内提交，任一 SQL 失败整体回滚；
 *   G4 校验回显：逐行给出“第几行、学号、原因”，不再把非法成绩当缺考吞掉。
 */
@WebServlet({"/teacher/export", "/teacher/import"})
@MultipartConfig(maxFileSize = 10 * 1024 * 1024)
public class ImportExportServlet extends HttpServlet {

    private final ScoreDao scoreDao = new ScoreDao();
    private final StudentDao studentDao = new StudentDao();
    private final ScoreService scoreService = new ScoreService();
    private final AccessControl access = new AccessControl();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String uri = request.getRequestURI();
        if (uri.endsWith("/export")) {
            export(request, response);
        } else {
            response.sendRedirect(request.getContextPath() + "/teacher/scoreInput");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
        importExcel(request, response);
    }

    /** 导出: 按 班级+课程+学期+考试类型 导出xls */
    private void export(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession();
        Integer classId = parseInt(request.getParameter("classId"));
        Integer courseId = parseInt(request.getParameter("courseId"));
        String term = ScoreRules.normalizeTerm(request.getParameter("term"));
        String examType = ScoreRules.normalizeExamType(request.getParameter("examType"));
        if (term == null) term = ScoreRules.DEFAULT_TERM;
        if (examType == null) examType = "期末";

        if (classId == null || courseId == null) {
            deny(response, request, "导出需要先选择班级和课程");
            return;
        }
        if (!access.canEditScores(session, classId, courseId)) {
            deny(response, request, "该班级或课程不在你的负责范围内，无法导出成绩");
            return;
        }

        List<Map<String, Object>> rows = scoreDao.listByCondition(classId, courseId, term, examType);

        // 设置下载响应头
        response.setContentType("application/vnd.ms-excel;charset=UTF-8");
        String fileName = URLEncoder.encode("成绩表_" + term + "_" + examType + ".xls", "UTF-8");
        response.setHeader("Content-Disposition", "attachment;filename=" + fileName);

        ExcelUtil.exportScore(rows, response.getOutputStream());
    }

    /** 导入: 解析上传的xls, 按学号匹配学生, 批量写入成绩(单事务) */
    private void importExcel(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        HttpSession session = request.getSession();
        Integer courseId = parseInt(request.getParameter("courseId"));
        String term = ScoreRules.normalizeTerm(request.getParameter("term"));
        String examType = ScoreRules.normalizeExamType(request.getParameter("examType"));
        if (term == null) term = ScoreRules.DEFAULT_TERM;
        if (examType == null) examType = "期末";

        if (courseId == null) {
            backWithMessage(response, request, "导入需要先选择课程", courseId, term, examType);
            return;
        }
        if (!access.canAccessCourse(session, courseId)) {
            deny(response, request, "该课程不在你的负责范围内，无法导入成绩");
            return;
        }

        Part filePart = request.getPart("file");
        if (filePart == null || filePart.getSize() == 0) {
            backWithMessage(response, request, "未选择文件，请选择 .xls 成绩表后再导入", courseId, term, examType);
            return;
        }

        List<Map<String, Object>> items;
        try {
            items = ExcelUtil.parseScore(filePart.getInputStream());
        } catch (Exception e) {
            backWithMessage(response, request,
                    "文件解析失败：" + DbErrors.rootMessage(e) + "（请使用 .xls 模板，可先导出当前成绩表作为模板）",
                    courseId, term, examType);
            return;
        }
        if (items.isEmpty()) {
            backWithMessage(response, request, "文件里没有数据行（第 1 行应为表头）", courseId, term, examType);
            return;
        }

        // 教师只能导入本人班级学生的成绩；管理员不限
        Set<Integer> allowedStudentIds = AccessControl.isAdmin(session)
                ? null : studentDao.idsOfTeacherClasses(AccessControl.userId(session));

        ScoreService.ImportResult result;
        try {
            result = scoreService.importScores(courseId, term, examType, items, allowedStudentIds);
        } catch (Exception e) {
            backWithMessage(response, request,
                    "导入失败：" + DbErrors.rootMessage(e) + "（已整体回滚，未写入任何成绩）",
                    courseId, term, examType);
            return;
        }

        StringBuilder msg = new StringBuilder("导入完成：").append(result.summary());
        if (!result.problems.isEmpty()) {
            msg.append("。明细：");
            for (int i = 0; i < Math.min(5, result.problems.size()); i++) {
                if (i > 0) {
                    msg.append("；");
                }
                msg.append(result.problems.get(i));
            }
            if (result.problems.size() > 5) {
                msg.append(" 等 ").append(result.problems.size()).append(" 条");
            }
        }
        backWithMessage(response, request, msg.toString(), courseId, term, examType);
    }

    /** 用页面跳转 + 提示语返回录入页（PRG，避免刷新重复导入） */
    private void backWithMessage(HttpServletResponse response, HttpServletRequest request, String msg,
                                 Integer courseId, String term, String examType) throws IOException {
        response.sendRedirect(request.getContextPath() + "/teacher/scoreInput?courseId="
                + (courseId == null ? "" : courseId)
                + "&term=" + URLEncoder.encode(term, "UTF-8")
                + "&examType=" + URLEncoder.encode(examType, "UTF-8")
                + "&msg=" + URLEncoder.encode(msg, "UTF-8"));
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
