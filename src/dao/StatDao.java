package dao;

import java.util.List;
import java.util.Map;

/** 统计/分析专用DAO: 平均分、及格率、分数段、预警、图表数据 */
public class StatDao extends BaseDao {

    /**
     * 单班级单课程单次考试完整统计
     * 返回一行: total人数, avg_score, max, min, pass_count, pass_rate, 各分数段人数
     */
    public Map<String, Object> courseStat(int classId, int courseId, String term, String examType) {
        String sql = "SELECT COUNT(*) AS total, " +
                     "       ROUND(AVG(score), 1) AS avg_score, " +
                     "       MAX(score) AS max_score, " +
                     "       MIN(score) AS min_score, " +
                     "       SUM(CASE WHEN score >= 60 THEN 1 ELSE 0 END) AS pass_count, " +
                     "       ROUND(SUM(CASE WHEN score >= 60 THEN 1 ELSE 0 END) * 100.0 / COUNT(*), 1) AS pass_rate, " +
                     "       SUM(CASE WHEN score >= 90 THEN 1 ELSE 0 END) AS s_excellent, " +
                     "       SUM(CASE WHEN score >= 80 AND score < 90 THEN 1 ELSE 0 END) AS s_good, " +
                     "       SUM(CASE WHEN score >= 70 AND score < 80 THEN 1 ELSE 0 END) AS s_medium, " +
                     "       SUM(CASE WHEN score >= 60 AND score < 70 THEN 1 ELSE 0 END) AS s_pass, " +
                     "       SUM(CASE WHEN score < 60 THEN 1 ELSE 0 END) AS s_fail " +
                     "FROM score WHERE course_id = ? AND term = ? AND exam_type = ? " +
                     "AND student_id IN (SELECT id FROM student WHERE class_id = ?)";
        List<Map<String, Object>> list = executeQuery(sql, courseId, term, examType, classId);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 各班级某课程平均分(柱状图: 班级横向对比) */
    public List<Map<String, Object>> classAvgByCourse(int courseId, String term, String examType) {
        String sql = "SELECT c.class_name, ROUND(AVG(s.score), 1) AS avg_score " +
                     "FROM score s JOIN student st ON s.student_id = st.id " +
                     "JOIN class_info c ON st.class_id = c.id " +
                     "WHERE s.course_id = ? AND s.term = ? AND s.exam_type = ? " +
                     "GROUP BY c.id ORDER BY c.id";
        return executeQuery(sql, courseId, term, examType);
    }

    /** 某课程各班级及格人数/不及格人数(堆叠柱状图或双柱) */
    public List<Map<String, Object>> classPassByCourse(int courseId, String term, String examType) {
        String sql = "SELECT c.class_name, " +
                     "SUM(CASE WHEN s.score >= 60 THEN 1 ELSE 0 END) AS pass_cnt, " +
                     "SUM(CASE WHEN s.score < 60 THEN 1 ELSE 0 END) AS fail_cnt " +
                     "FROM score s JOIN student st ON s.student_id = st.id " +
                     "JOIN class_info c ON st.class_id = c.id " +
                     "WHERE s.course_id = ? AND s.term = ? AND s.exam_type = ? " +
                     "GROUP BY c.id ORDER BY c.id";
        return executeQuery(sql, courseId, term, examType);
    }

    /** 预警名单: 成绩低于预警线的学生(可按班级/课程筛选) */
    public List<Map<String, Object>> warnList(Integer classId, Integer courseId, String term, double line) {
        return warnList(classId, courseId, term, line, null);
    }

    /**
     * 预警名单（带教师数据范围，G3）
     * teacherId 非空时只统计“本人班主任的班级”或“本人任教的课程”下的成绩，
     * 即使班级/课程都不筛选，也不会把其他教师的数据带出来。
     */
    public List<Map<String, Object>> warnList(Integer classId, Integer courseId, String term,
                                              double line, Integer teacherId) {
        StringBuilder sql = new StringBuilder(
                "SELECT st.student_no, st.name, c.class_name, cu.course_name, s.score, s.term, s.exam_type " +
                "FROM score s JOIN student st ON s.student_id = st.id " +
                "JOIN class_info c ON st.class_id = c.id " +
                "JOIN course cu ON s.course_id = cu.id " +
                "WHERE s.score < ? AND s.term = ? ");
        List<Object> params = new java.util.ArrayList<Object>();
        params.add(line);
        params.add(term);
        if (teacherId != null) {
            sql.append("AND (st.class_id IN (SELECT id FROM class_info WHERE teacher_id = ?) ")
               .append("OR s.course_id IN (SELECT id FROM course WHERE teacher_id = ?)) ");
            params.add(teacherId);
            params.add(teacherId);
        }
        if (classId != null) {
            sql.append("AND st.class_id = ? ");
            params.add(classId);
        }
        if (courseId != null) {
            sql.append("AND s.course_id = ? ");
            params.add(courseId);
        }
        sql.append("ORDER BY s.score");
        return executeQuery(sql.toString(), params.toArray());
    }
}
