package util;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;

/**
 * 统一错误输出（与 util/ErrorCode 配套）
 *
 * <p>约定：页面请求输出中文提示卡（403/400/409/500 都走这里，不再让容器抛堆栈页）；
 * JSON 请求输出 {"code":40100,"message":"..."}，前端按 code 判断。</p>
 */
public final class ErrorResponder {

    private ErrorResponder() {
    }

    /** 页面型错误：渲染提示卡，带错误码，样式复用 css/style.css */
    public static void page(HttpServletResponse response, HttpServletRequest request,
                            ErrorCode code, String detail) throws IOException {
        String message = (detail == null || detail.trim().isEmpty()) ? code.defaultMessage() : detail;
        String ctx = request == null ? "" : request.getContextPath();
        response.setStatus(code.httpStatus());
        response.setContentType("text/html;charset=UTF-8");
        response.getWriter().write("<!DOCTYPE html><html><head><meta charset='UTF-8'>"
                + "<title>" + escape(code.defaultMessage()) + "</title>"
                + "<link rel='stylesheet' href='" + ctx + "/css/style.css'></head><body>"
                + "<div class='card' style='margin-top:60px'>"
                + "<h3>" + escape(code.defaultMessage()) + "</h3>"
                + "<p>" + escape(message) + "</p>"
                + "<p class='tip'>错误码：" + code.code() + "</p>"
                + "<p><a href='" + ctx + "/index.jsp'>返回首页</a></p>"
                + "</div></body></html>");
    }

    /** 页面型错误：默认文案（如“操作被拒绝”） */
    public static void page(HttpServletResponse response, HttpServletRequest request, ErrorCode code)
            throws IOException {
        page(response, request, code, null);
    }

    /** JSON 型错误：给 /chartData 等数据接口用 */
    public static void json(HttpServletResponse response, ErrorCode code, String message) throws IOException {
        String text = (message == null || message.trim().isEmpty()) ? code.defaultMessage() : message;
        response.setStatus(code.httpStatus());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":" + code.code()
                + ",\"message\":\"" + escapeJson(text) + "\"}");
    }

    /** 把异常归类成错误码：SQL 约束冲突走 409，其余走 500 */
    public static ErrorCode classify(Throwable e) {
        Throwable t = e;
        while (t != null) {
            if (t instanceof SQLException) {
                SQLException se = (SQLException) t;
                ErrorCode mapped = ErrorCode.fromSqlVendorCode(se.getErrorCode());
                if (mapped != ErrorCode.INTERNAL) {
                    return mapped;
                }
            }
            t = t.getCause();
        }
        return ErrorCode.INTERNAL;
    }

    private static String escape(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private static String escapeJson(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\r", "").replace("\n", " ");
    }
}
