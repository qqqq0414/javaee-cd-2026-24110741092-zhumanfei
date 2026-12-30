package service;

import dao.CourseDao;
import dao.ScoreDao;
import util.DBUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

/**
 * 课程删除的跨表操作（G2：成绩 + 课程同一事务）
 */
public class CourseService {

    public static class DeleteResult {
        public final String courseName;
        public final int scoreCount;

        public DeleteResult(String courseName, int scoreCount) {
            this.courseName = courseName;
            this.scoreCount = scoreCount;
        }

        public boolean found() {
            return courseName != null;
        }
    }

    private final CourseDao courseDao = new CourseDao();
    private final ScoreDao scoreDao = new ScoreDao();

    /** 删除课程：先清空该课程全部成绩，再删课程；失败整体回滚 */
    public DeleteResult deleteCourse(int courseId) throws SQLException {
        final String[] courseName = new String[1];
        final int[] scoreCount = new int[1];
        DBUtil.inTransaction(new DBUtil.TxWork() {
            @Override
            public void run(Connection conn) throws SQLException {
                Map<String, Object> course = courseDao.findById(courseId);
                if (course == null) {
                    return;
                }
                courseName[0] = String.valueOf(course.get("course_name"));
                Object cnt = scoreDao.queryCountByCourse(conn, courseId);
                scoreCount[0] = cnt == null ? 0 : ((Number) cnt).intValue();
                scoreDao.deleteByCourse(conn, courseId);
                courseDao.delete(conn, courseId);
            }
        });
        return new DeleteResult(courseName[0], scoreCount[0]);
    }
}
