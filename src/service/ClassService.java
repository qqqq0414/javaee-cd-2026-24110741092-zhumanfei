package service;

import dao.ClassDao;
import dao.StudentDao;
import dao.UserDao;
import util.DBUtil;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/**
 * 班级删除的跨表操作（G2：班级 + 学生 + 成绩 + 账号同一事务）
 */
public class ClassService {

    /** 删除结果，供页面提示使用（不放在 Service 字段上，避免多线程互相覆盖） */
    public static class DeleteResult {
        public final String className;
        public final int studentCount;

        public DeleteResult(String className, int studentCount) {
            this.className = className;
            this.studentCount = studentCount;
        }

        public boolean found() {
            return className != null;
        }
    }

    private final ClassDao classDao = new ClassDao();
    private final StudentDao studentDao = new StudentDao();
    private final UserDao userDao = new UserDao();

    /**
     * 删除班级：先清理班内每个学生的成绩与登录账号，再删学生，最后删班级。
     * 中途任何一步失败都会整体回滚，不会出现“班级删了、学生还在”的残留。
     */
    public DeleteResult deleteClass(int classId) throws SQLException {
        final String[] className = new String[1];
        final int[] studentCount = new int[1];
        DBUtil.inTransaction(new DBUtil.TxWork() {
            @Override
            public void run(Connection conn) throws SQLException {
                Map<String, Object> clazz = classDao.findById(classId);
                if (clazz == null) {
                    return;
                }
                className[0] = String.valueOf(clazz.get("class_name"));
                List<Map<String, Object>> students = studentDao.listByClassWithUser(conn, classId);
                studentCount[0] = students.size();
                for (Map<String, Object> s : students) {
                    int stuId = ((Number) s.get("id")).intValue();
                    studentDao.deleteScoreByStudent(conn, stuId);
                    studentDao.delete(conn, stuId);
                    Object uid = s.get("user_id");
                    if (uid != null) {
                        userDao.delete(conn, ((Number) uid).intValue());
                    }
                }
                classDao.delete(conn, classId);
            }
        });
        return new DeleteResult(className[0], studentCount[0]);
    }
}
