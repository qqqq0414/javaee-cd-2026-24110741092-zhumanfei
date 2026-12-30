package util;

/**
 * 统一错误码（第二轮评语整改项：在 util 下提供 ErrorCode 枚举与统一错误处理）
 *
 * 编码分段与《接口清单》第 6 节一致：
 *   40100 未登录/会话过期；40300 无角色或数据权限；40001 参数缺失或格式错误；
 *   40901 唯一约束冲突；40902 外键引用冲突；50000 服务器内部错误。
 *
 * 页面请求渲染成中文提示卡（不再出现容器堆栈页），JSON 请求返回 {code,message}。
 */
public enum ErrorCode {

    UNAUTHORIZED(40100, 401, "登录状态已过期，请重新登录"),
    FORBIDDEN(40300, 403, "操作被拒绝"),
    BAD_REQUEST(40001, 400, "请求参数不正确"),
    CONFLICT_UNIQUE(40901, 409, "数据已存在"),
    CONFLICT_REFERENCE(40902, 409, "该数据被其他记录引用，无法删除"),
    INTERNAL(50000, 500, "服务器处理失败，请稍后重试");

    private final int code;
    private final int httpStatus;
    private final String defaultMessage;

    ErrorCode(int code, int httpStatus, String defaultMessage) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.defaultMessage = defaultMessage;
    }

    public int code() {
        return code;
    }

    public int httpStatus() {
        return httpStatus;
    }

    public String defaultMessage() {
        return defaultMessage;
    }

    /** 由 SQLException 的 vendor code 归类（1062 唯一键、1451/1452 外键、1406 数据超长） */
    public static ErrorCode fromSqlVendorCode(int vendorCode) {
        if (vendorCode == 1062) {
            return CONFLICT_UNIQUE;
        }
        if (vendorCode == 1451 || vendorCode == 1452) {
            return CONFLICT_REFERENCE;
        }
        if (vendorCode == 1406) {
            return BAD_REQUEST;
        }
        return INTERNAL;
    }
}
