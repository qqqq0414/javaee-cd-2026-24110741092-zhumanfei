package service;

import dao.ScoreDao;
import dao.StudentDao;
import util.DBUtil;
import util.ScoreRules;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 成绩批量写入与 Excel 导入（G2 事务 + G4 校验回显）
 *
 * 两条路径共用一个事务：要么全部写入成功，要么整体回滚，
 * 不存在“导了一半、前面几十条已经进库”的脏数据。
 */
public class ScoreService {

    /** 一条待保存的成绩：学生id + 学号（仅用于提示）+ 用户输入的原始文本 */
    public static class Entry {
        public final int studentId;
        public final String studentNo;
        public final String rawValue;

        public Entry(int studentId, String studentNo, String rawValue) {
            this.studentId = studentId;
            this.studentNo = studentNo;
            this.rawValue = rawValue;
        }
    }

    /** 批量保存结果 */
    public static class BatchResult {
        /** 成功写入条数 */
        public int saved;
        /** 清空为缺考（NULL）的条数 */
        public int cleared;
        /** 因非法被拒绝的条数 */
        public int rejected;
        /** 逐条可读错误说明，最多保留 20 条，避免提示过长 */
        public final List<String> problems = new ArrayList<>();

        protected void addProblem(String msg) {
            rejected++;
            if (problems.size() < 20) {
                problems.add(msg);
            }
        }

        /** 页面提示用的一句话摘要 */
        public String summary() {
            StringBuilder sb = new StringBuilder();
            sb.append("保存成功 ").append(saved).append(" 条");
            if (cleared > 0) {
                sb.append("，清空/缺考 ").append(cleared).append(" 条");
            }
            if (rejected > 0) {
                sb.append("；有 ").append(rejected).append(" 条未保存");
            }
            return sb.toString();
        }
    }

    /** 导入结果（在批量结果上增加“学号不存在”和“不在本人班级”的统计） */
    public static class ImportResult extends BatchResult {
        /** 学号在库里找不到 */
        public int unknownStudentNo;
        /** 学号不在当前教师负责的班级内 */
        public int outOfScope;

        @Override
        public String summary() {
            StringBuilder sb = new StringBuilder(super.summary());
            if (unknownStudentNo > 0) {
                sb.append("；学号不存在 ").append(unknownStudentNo).append(" 条");
            }
            if (outOfScope > 0) {
                sb.append("；不在本人负责班级 ").append(outOfScope).append(" 条");
            }
            return sb.toString();
        }
    }

    private final ScoreDao scoreDao = new ScoreDao();
    private final StudentDao studentDao = new StudentDao();

    /**
     * 录入页批量保存：空值=缺考（清空），非法值逐条记录原因后跳过，其余在一个事务内写入。
     */
    public BatchResult saveBatch(final int courseId, final String term, final String examType,
                                List<Entry> entries) throws SQLException {
        final BatchResult result = new BatchResult();
        DBUtil.inTransaction(new DBUtil.TxWork() {
            @Override
            public void run(Connection conn) throws SQLException {
                for (Entry e : entries) {
                    String label = e.studentNo == null ? ("学生id=" + e.studentId) : ("学号 " + e.studentNo);
                    Double value;
                    try {
                        value = ScoreRules.parseScore(e.rawValue);
                    } catch (NumberFormatException ex) {
                        result.addProblem(label + " 的成绩“" + e.rawValue + "”不是数字，未保存");
                        continue;
                    }
                    if (value == null) {
                        scoreDao.saveOrUpdate(conn, e.studentId, courseId, term, examType, null);
                        result.cleared++;
                        continue;
                    }
                    if (!ScoreRules.inRange(value)) {
                        result.addProblem(label + " 的成绩 " + trimNumber(value)
                                + " 超出 0~100，未保存");
                        continue;
                    }
                    if (!ScoreRules.hasValidPrecision(value)) {
                        result.addProblem(label + " 的成绩 " + trimNumber(value)
                                + " 小数超过 1 位，未保存");
                        continue;
                    }
                    scoreDao.saveOrUpdate(conn, e.studentId, courseId, term, examType, value);
                    result.saved++;
                }
            }
        });
        return result;
    }

    /**
     * Excel 导入：逐行按学号匹配学生后写入。
     *
     * @param allowedStudentIds 允许写入的学生id集合；null 表示不限制（管理员）
     */
    public ImportResult importScores(final int courseId, final String term, final String examType,
                                     List<Map<String, Object>> items,
                                     final Set<Integer> allowedStudentIds) throws SQLException {
        final ImportResult result = new ImportResult();
        DBUtil.inTransaction(new DBUtil.TxWork() {
            @Override
            public void run(Connection conn) throws SQLException {
                for (int i = 0; i < items.size(); i++) {
                    Map<String, Object> item = items.get(i);
                    int rowNo = i + 2;   // Excel 表头占第 1 行
                    String studentNo = item.get("student_no") == null ? "" : String.valueOf(item.get("student_no")).trim();
                    if (studentNo.isEmpty()) {
                        result.addProblem("第 " + rowNo + " 行学号为空，未导入");
                        continue;
                    }
                    Map<String, Object> stu = studentDao.findByNo(conn, studentNo);
                    if (stu == null) {
                        result.unknownStudentNo++;
                        continue;
                    }
                    int studentId = ((Number) stu.get("id")).intValue();
                    if (allowedStudentIds != null && !allowedStudentIds.contains(studentId)) {
                        result.outOfScope++;
                        continue;
                    }
                    Object scoreObj = item.get("score");
                    Double value = null;
                    if (scoreObj != null) {
                        try {
                            value = scoreObj instanceof Number
                                    ? ((Number) scoreObj).doubleValue()
                                    : Double.parseDouble(String.valueOf(scoreObj).trim());
                        } catch (NumberFormatException ex) {
                            result.addProblem("第 " + rowNo + " 行（学号 " + studentNo + "）成绩不是数字，未导入");
                            continue;
                        }
                        if (!ScoreRules.inRange(value)) {
                            result.addProblem("第 " + rowNo + " 行（学号 " + studentNo + "）成绩 "
                                    + trimNumber(value) + " 超出 0~100，未导入");
                            continue;
                        }
                        if (!ScoreRules.hasValidPrecision(value)) {
                            result.addProblem("第 " + rowNo + " 行（学号 " + studentNo + "）成绩 "
                                    + trimNumber(value) + " 小数超过 1 位，未导入");
                            continue;
                        }
                    }
                    scoreDao.saveOrUpdate(conn, studentId, courseId, term, examType, value);
                    if (value == null) {
                        result.cleared++;
                    } else {
                        result.saved++;
                    }
                }
            }
        });
        return result;
    }

    /** 提示里去掉多余的 .0 */
    private static String trimNumber(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
