package dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/** 学生表DAO */
public class StudentDao extends BaseDao {

    /** 学生列表(联出班级名) */
    public List<Map<String, Object>> list() {
        String sql = "SELECT st.id, st.student_no, st.name, st.class_id, st.user_id, c.class_name " +
                     "FROM student st LEFT JOIN class_info c ON st.class_id = c.id ORDER BY st.student_no";
        return executeQuery(sql);
    }

    /** 某班学生列表 */
    public List<Map<String, Object>> listByClass(int classId) {
        return executeQuery("SELECT id, student_no, name FROM student WHERE class_id = ? ORDER BY student_no", classId);
    }

    /** 某班学生列表(含账号id, 删除联动用) */
    public List<Map<String, Object>> listByClassWithUser(int classId) {
        return executeQuery("SELECT id, user_id FROM student WHERE class_id = ?", classId);
    }

    /** 某班学生列表(含账号id), 复用事务连接 */
    public List<Map<String, Object>> listByClassWithUser(Connection conn, int classId) throws SQLException {
        return executeQuery(conn, "SELECT id, user_id FROM student WHERE class_id = ?", classId);
    }

    /** 按学号查学生 */
    public Map<String, Object> findByNo(String studentNo) {
        List<Map<String, Object>> list = executeQuery("SELECT * FROM student WHERE student_no = ?", studentNo);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 按学号查学生, 复用事务连接 */
    public Map<String, Object> findByNo(Connection conn, String studentNo) throws SQLException {
        List<Map<String, Object>> list = executeQuery(conn, "SELECT * FROM student WHERE student_no = ?", studentNo);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 按学生id查 */
    public Map<String, Object> findById(int id) {
        List<Map<String, Object>> list = executeQuery("SELECT * FROM student WHERE id = ?", id);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 按学生id查, 复用事务连接 */
    public Map<String, Object> findById(Connection conn, int id) throws SQLException {
        List<Map<String, Object>> list = executeQuery(conn, "SELECT * FROM student WHERE id = ?", id);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 按登录账号id查学生 */
    public Map<String, Object> findByUserId(int userId) {
        List<Map<String, Object>> list = executeQuery("SELECT * FROM student WHERE user_id = ?", userId);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 查学生所在班级名(成绩单用) */
    public String findClassNameByStudent(int studentId) {
        String sql = "SELECT c.class_name FROM student st JOIN class_info c ON st.class_id = c.id WHERE st.id = ?";
        List<Map<String, Object>> list = executeQuery(sql, studentId);
        return list.isEmpty() ? "" : String.valueOf(list.get(0).get("class_name"));
    }

    /** 该学生所属班级的班主任id（行级权限判断用） */
    public Integer teacherIdOfStudent(int studentId) {
        Object o = querySingle("SELECT c.teacher_id FROM student st JOIN class_info c ON st.class_id = c.id WHERE st.id = ?",
                studentId);
        return o == null ? null : ((Number) o).intValue();
    }

    /** 某教师名下班级的全部学生id（Excel 导入逐行鉴权用） */
    public java.util.Set<Integer> idsOfTeacherClasses(int teacherId) {
        List<Map<String, Object>> rows = executeQuery(
                "SELECT id FROM student WHERE class_id IN (SELECT id FROM class_info WHERE teacher_id = ?)", teacherId);
        java.util.Set<Integer> ids = new java.util.HashSet<>();
        for (Map<String, Object> row : rows) {
            ids.add(((Number) row.get("id")).intValue());
        }
        return ids;
    }

    public void add(String studentNo, String name, int classId, int userId) {
        executeUpdate("INSERT INTO student(student_no, name, class_id, user_id) VALUES(?,?,?,?)",
                studentNo, name, classId, userId);
    }

    /** 新增学生, 复用事务连接 */
    public void add(Connection conn, String studentNo, String name, int classId, int userId) throws SQLException {
        executeUpdate(conn, "INSERT INTO student(student_no, name, class_id, user_id) VALUES(?,?,?,?)",
                studentNo, name, classId, userId);
    }

    public void update(int id, String studentNo, String name, int classId) {
        executeUpdate("UPDATE student SET student_no=?, name=?, class_id=? WHERE id=?",
                studentNo, name, classId, id);
    }

    /** 删除学生(成绩与账号由事务边界一并清理) */
    public void delete(int id) {
        executeUpdate("DELETE FROM student WHERE id = ?", id);
    }

    /** 删除学生, 复用事务连接 */
    public void delete(Connection conn, int id) throws SQLException {
        executeUpdate(conn, "DELETE FROM student WHERE id = ?", id);
    }

    public void deleteScoreByStudent(int studentId) {
        executeUpdate("DELETE FROM score WHERE student_id = ?", studentId);
    }

    /** 删除学生成绩, 复用事务连接 */
    public void deleteScoreByStudent(Connection conn, int studentId) throws SQLException {
        executeUpdate(conn, "DELETE FROM score WHERE student_id = ?", studentId);
    }

    public void deleteUserByStudent(int userId) {
        executeUpdate("DELETE FROM user WHERE id = ?", userId);
    }
}
