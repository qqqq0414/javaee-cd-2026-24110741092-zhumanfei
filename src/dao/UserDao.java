package dao;

import util.PasswordUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/** 用户表DAO */
public class UserDao extends BaseDao {

    /**
     * 按登录名查用户(含角色, password为哈希或历史明文), 找不到返回null
     * 注意: 本方法返回整行, 仅用于登录校验, 不要在页面直接回显 password 字段。
     */
    public Map<String, Object> findByUsername(String username) {
        String sql = "SELECT * FROM user WHERE username = ?";
        List<Map<String, Object>> list = executeQuery(sql, username);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 按id查用户 */
    public Map<String, Object> findById(int id) {
        List<Map<String, Object>> list = executeQuery("SELECT id, username, role, real_name FROM user WHERE id = ?", id);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 当前存储的口令值（哈希串或历史明文），用于登录校验与惰性升级 */
    public String passwordOf(int userId) {
        Object o = querySingle("SELECT password FROM user WHERE id = ?", userId);
        return o == null ? null : String.valueOf(o);
    }

    /** 更新口令（调用方传入 PasswordUtil.hash 的结果） */
    public void updatePassword(int userId, String passwordHash) {
        executeUpdate("UPDATE user SET password = ? WHERE id = ?", passwordHash, userId);
    }

    /** 查询所有教师(用于班级/课程下拉选择班主任、授课教师) */
    public List<Map<String, Object>> listTeachers() {
        return executeQuery("SELECT id, real_name FROM user WHERE role = 'teacher' ORDER BY id");
    }

    /** 新增一个登录账号, 返回新id (独立事务) */
    public int addUser(String username, String password, String role, String realName) {
        executeUpdate("INSERT INTO user(username,password,role,real_name) VALUES(?,?,?,?)",
                username, password, role, realName);
        return lastInsertId();
    }

    /** 新增登录账号, 复用事务连接 */
    public int addUser(Connection conn, String username, String password, String role, String realName)
            throws SQLException {
        executeUpdate(conn, "INSERT INTO user(username,password,role,real_name) VALUES(?,?,?,?)",
                username, password, role, realName);
        return lastInsertId(conn);
    }

    /** 新增学生账号: 用户名=学号, 初始口令默认 123456(存哈希), 首次登录建议修改 */
    public int addStudentAccount(String username, String realName) {
        return addUser(username, PasswordUtil.hash("123456"), "student", realName);
    }

    /** 删除用户 */
    public void delete(int id) {
        executeUpdate("DELETE FROM user WHERE id = ?", id);
    }

    /** 删除用户, 复用事务连接 */
    public void delete(Connection conn, int id) throws SQLException {
        executeUpdate(conn, "DELETE FROM user WHERE id = ?", id);
    }

    /** 取最近插入的自增id */
    private int lastInsertId() {
        Object o = querySingle("SELECT LAST_INSERT_ID()");
        return o == null ? 0 : ((Number) o).intValue();
    }

    /** 取最近插入的自增id, 必须在同一事务连接上执行 */
    private int lastInsertId(Connection conn) throws SQLException {
        Object o = querySingle(conn, "SELECT LAST_INSERT_ID()");
        return o == null ? 0 : ((Number) o).intValue();
    }
}
