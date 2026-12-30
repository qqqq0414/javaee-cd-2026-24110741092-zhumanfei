package service;

import dao.StudentDao;
import dao.UserDao;
import util.DBUtil;
import util.PasswordUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

/**
 * 学生相关的跨表操作（G2：student + user 两张表的写入/清理放进同一事务）
 */
public class StudentService {

    /** 新建学生的初始口令（入库时已哈希） */
    public static final String DEFAULT_STUDENT_PASSWORD = "123456";

    private final StudentDao studentDao = new StudentDao();
    private final UserDao userDao = new UserDao();

    /**
     * 新增学生：先建登录账号（用户名=学号），再建学生记录。
     * 任一失败整体回滚，不会留下“有账号没学生”的孤儿数据。
     *
     * @throws IllegalStateException 学号已存在（业务校验，可读提示）
     */
    public void createStudent(String studentNo, String name, int classId) throws SQLException {
        DBUtil.inTransaction(new DBUtil.TxWork() {
            @Override
            public void run(Connection conn) throws SQLException {
                if (studentDao.findByNo(conn, studentNo) != null) {
                    throw new IllegalStateException("学号 " + studentNo + " 已存在，未重复创建");
                }
                String hash = PasswordUtil.hash(DEFAULT_STUDENT_PASSWORD);
                int userId = userDao.addUser(conn, studentNo, hash, "student", name);
                studentDao.add(conn, studentNo, name, classId, userId);
            }
        });
    }

    /**
     * 删除学生：成绩 → 学生 → 登录账号，同一事务。
     *
     * @return 实际删除的学生姓名，学生不存在时返回 null
     */
    public String deleteStudent(int studentId) throws SQLException {
        final String[] deletedName = new String[1];
        DBUtil.inTransaction(new DBUtil.TxWork() {
            @Override
            public void run(Connection conn) throws SQLException {
                Map<String, Object> stu = studentDao.findById(conn, studentId);
                if (stu == null) {
                    return;
                }
                deletedName[0] = String.valueOf(stu.get("name"));
                studentDao.deleteScoreByStudent(conn, studentId);
                studentDao.delete(conn, studentId);
                Object uid = stu.get("user_id");
                if (uid != null) {
                    userDao.delete(conn, ((Number) uid).intValue());
                }
            }
        });
        return deletedName[0];
    }
}
