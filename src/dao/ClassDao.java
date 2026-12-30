package dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/** 班级表DAO */
public class ClassDao extends BaseDao {

    /** 班级列表(联出班主任姓名) */
    public List<Map<String, Object>> list() {
        String sql = "SELECT c.id, c.class_name, c.teacher_id, u.real_name AS teacher_name " +
                     "FROM class_info c LEFT JOIN user u ON c.teacher_id = u.id ORDER BY c.id";
        return executeQuery(sql);
    }

    /** 班级下拉列表(只需id和名称) */
    public List<Map<String, Object>> listSimple() {
        return executeQuery("SELECT id, class_name FROM class_info ORDER BY id");
    }

    /** 某班主任名下的班级下拉列表 (G3 行级权限: 教师只看自己的班) */
    public List<Map<String, Object>> listSimpleByTeacher(int teacherId) {
        return executeQuery("SELECT id, class_name FROM class_info WHERE teacher_id = ? ORDER BY id", teacherId);
    }

    /** 按id查班级 */
    public Map<String, Object> findById(int id) {
        List<Map<String, Object>> list = executeQuery("SELECT * FROM class_info WHERE id = ?", id);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 该班级的班主任id (G3 行级权限判断) */
    public Integer teacherIdOf(int classId) {
        Object o = querySingle("SELECT teacher_id FROM class_info WHERE id = ?", classId);
        return o == null ? null : ((Number) o).intValue();
    }

    /** 新增班级 */
    public void add(String className, Integer teacherId) {
        executeUpdate("INSERT INTO class_info(class_name, teacher_id) VALUES(?,?)", className, teacherId);
    }

    /** 修改班级 */
    public void update(int id, String className, Integer teacherId) {
        executeUpdate("UPDATE class_info SET class_name=?, teacher_id=? WHERE id=?", className, teacherId, id);
    }

    /** 删除班级(学生/成绩/账号由事务边界一并清理) */
    public void delete(int id) {
        executeUpdate("DELETE FROM class_info WHERE id = ?", id);
    }

    /** 删除班级, 复用事务连接 */
    public void delete(Connection conn, int id) throws SQLException {
        executeUpdate(conn, "DELETE FROM class_info WHERE id = ?", id);
    }
}
