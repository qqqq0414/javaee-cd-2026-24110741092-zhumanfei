package util;

import java.sql.SQLException;

/**
 * 把 JDBC 异常翻译成用户能看懂的原因（G1：唯一约束/外键冲突不再直接抛 500 或裸异常页）
 */
public final class DbErrors {

    /** MySQL 唯一键冲突 */
    private static final int ER_DUP_ENTRY = 1062;
    /** MySQL 外键约束：删除/更新被引用行 */
    private static final int ER_ROW_IS_REFERENCED = 1451;
    /** MySQL 外键约束：插入/更新子表找不到父行 */
    private static final int ER_NO_REFERENCED_ROW = 1452;

    private DbErrors() {
    }

    /** 沿异常链判断是否唯一键冲突 */
    public static boolean isDuplicate(Throwable t) {
        return hasErrorCode(t, ER_DUP_ENTRY);
    }

    /** 沿异常链判断是否外键约束失败 */
    public static boolean isForeignKey(Throwable t) {
        return hasErrorCode(t, ER_ROW_IS_REFERENCED) || hasErrorCode(t, ER_NO_REFERENCED_ROW);
    }

    /** 取最内层异常的消息，用于日志/调试提示 */
    public static String rootMessage(Throwable t) {
        Throwable cur = t;
        while (cur.getCause() != null && cur.getCause() != cur) {
            cur = cur.getCause();
        }
        return cur.getMessage() == null ? cur.getClass().getSimpleName() : cur.getMessage();
    }

    private static boolean hasErrorCode(Throwable t, int code) {
        Throwable cur = t;
        int guard = 0;
        while (cur != null && guard++ < 20) {
            if (cur instanceof SQLException && ((SQLException) cur).getErrorCode() == code) {
                return true;
            }
            cur = cur.getCause();
        }
        return false;
    }
}
