package dao;

import util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 通用数据访问基类
 * 所有DAO继承本类, 获得三类基础方法(每类都有两个版本):
 *   1. executeUpdate / executeQuery / querySingle            —— 自行取连接, 用于单条语句
 *   2. executeUpdate(conn, ...) 等同名重载                    —— 复用外部事务连接 (G2)
 * 全程使用PreparedStatement, 参数用?占位, 天然防SQL注入
 */
public abstract class BaseDao {

    /** 通用增删改, 返回受影响行数 (独立连接) */
    protected int executeUpdate(String sql, Object... params) {
        Connection conn = null;
        PreparedStatement ps = null;
        try {
            conn = DBUtil.getConnection();
            ps = conn.prepareStatement(sql);
            bindParams(ps, params);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("SQL执行失败: " + sql, e);
        } finally {
            DBUtil.close(conn, ps);
        }
    }

    /** 通用增删改, 复用调用方事务连接; SQLException 交由事务边界处理 */
    protected int executeUpdate(Connection conn, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bindParams(ps, params);
            return ps.executeUpdate();
        }
    }

    /** 通用查询, 返回List<Map<String,Object>>, Map的key是数据库列名 (独立连接) */
    protected List<Map<String, Object>> executeQuery(String sql, Object... params) {
        Connection conn = null;
        PreparedStatement ps = null;
        ResultSet rs = null;
        try {
            conn = DBUtil.getConnection();
            ps = conn.prepareStatement(sql);
            bindParams(ps, params);
            rs = ps.executeQuery();
            return readRows(rs);
        } catch (SQLException e) {
            throw new RuntimeException("SQL执行失败: " + sql, e);
        } finally {
            DBUtil.close(conn, ps, rs);
        }
    }

    /** 通用查询, 复用调用方事务连接 */
    protected List<Map<String, Object>> executeQuery(Connection conn, String sql, Object... params)
            throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return readRows(rs);
            }
        }
    }

    /** 查询单个值 (如 SELECT COUNT(*), SELECT AVG(score)) */
    protected Object querySingle(String sql, Object... params) {
        List<Map<String, Object>> list = executeQuery(sql, params);
        if (list.isEmpty()) {
            return null;
        }
        // 取第一行第一个值
        return list.get(0).values().iterator().next();
    }

    /** 查询单个值, 复用调用方事务连接 */
    protected Object querySingle(Connection conn, String sql, Object... params) throws SQLException {
        List<Map<String, Object>> list = executeQuery(conn, sql, params);
        return list.isEmpty() ? null : list.get(0).values().iterator().next();
    }

    /** ResultSet -> List<Map<String,Object>>, 列名统一小写方便EL取值 */
    private List<Map<String, Object>> readRows(ResultSet rs) throws SQLException {
        List<Map<String, Object>> list = new ArrayList<>();
        ResultSetMetaData md = rs.getMetaData();
        int columnCount = md.getColumnCount();
        while (rs.next()) {
            Map<String, Object> row = new HashMap<>();
            for (int i = 1; i <= columnCount; i++) {
                row.put(md.getColumnLabel(i).toLowerCase(), rs.getObject(i));
            }
            list.add(row);
        }
        return list;
    }

    /** 把可变参数按顺序绑定到PreparedStatement的?上 */
    private void bindParams(PreparedStatement ps, Object... params) throws SQLException {
        if (params != null) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
        }
    }
}
