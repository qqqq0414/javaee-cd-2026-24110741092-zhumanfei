<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html>
<head>
<meta charset="UTF-8">
<title>修改密码</title>

    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css?v=2">
</head>
<body class="login-body">
<div class="login-box">
    <h2>修改密码</h2>
    <div class="sub">当前账号：${sessionScope.username}（${sessionScope.role == 'admin' ? '管理员' : sessionScope.role == 'teacher' ? '教师' : '学生'}）</div>

    <c:if test="${not empty error}">
        <div class="error">${error}</div>
    </c:if>
    <c:if test="${not empty success}">
        <div class="ok">${success}</div>
    </c:if>

    <form action="${pageContext.request.contextPath}/password" method="post">
        <input type="password" name="oldPassword" placeholder="原密码" required>
        <input type="password" name="newPassword" placeholder="新密码（至少 8 位，不能全是数字）" required>
        <input type="password" name="confirmPassword" placeholder="再次输入新密码" required>
        <button type="submit">保存新密码</button>
    </form>

    <div class="tip">
        密码使用 PBKDF2（随机盐 + 12 万次迭代）哈希后存储，数据库里看不到明文。<br>
        <a href="${pageContext.request.contextPath}/index.jsp">返回首页</a>
    </div>
</div>
</body>
</html>
