package dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/** 课程表DAO */
public class CourseDao extends BaseDao {

    /** 课程列表(联出授课教师姓名) */
    public List<Map<String, Object>> list() {
        String sql = "SELECT cu.id, cu.course_name, cu.teacher_id, u.real_name AS teacher_name " +
                     "FROM course cu LEFT JOIN user u ON cu.teacher_id = u.id ORDER BY cu.id";
        return executeQuery(sql);
    }

    /** 课程下拉列表 */
    public List<Map<String, Object>> listSimple() {
        return executeQuery("SELECT id, course_name FROM course ORDER BY id");
    }

    /** 某教师所授课程下拉列表 (G3 行级权限: 教师只看自己的课) */
    public List<Map<String, Object>> listSimpleByTeacher(int teacherId) {
        return executeQuery("SELECT id, course_name FROM course WHERE teacher_id = ? ORDER BY id", teacherId);
    }

    /** 按id查课程 */
    public Map<String, Object> findById(int id) {
        List<Map<String, Object>> list = executeQuery("SELECT * FROM course WHERE id = ?", id);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 该课程的授课教师id (G3 行级权限判断), 无教师时返回null */
    public Integer teacherIdOf(int courseId) {
        Object o = querySingle("SELECT teacher_id FROM course WHERE id = ?", courseId);
        return o == null ? null : ((Number) o).intValue();
    }

    public void add(String courseName, Integer teacherId) {
        executeUpdate("INSERT INTO course(course_name, teacher_id) VALUES(?,?)", courseName, teacherId);
    }

    public void update(int id, String courseName, Integer teacherId) {
        executeUpdate("UPDATE course SET course_name=?, teacher_id=? WHERE id=?", courseName, teacherId, id);
    }

    public void delete(int id) {
        executeUpdate("DELETE FROM course WHERE id = ?", id);
    }

    /** 删除课程, 复用事务连接 */
    public void delete(Connection conn, int id) throws SQLException {
        executeUpdate(conn, "DELETE FROM course WHERE id = ?", id);
    }
}
