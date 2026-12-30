<%@ page contentType="text/html;charset=UTF-8" language="java" isErrorPage="true" %>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <title>系统处理失败</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<div class="card" style="margin-top:60px">
    <h3>系统处理失败</h3>
    <p>这次操作没能完成，可能是数据库连接异常或数据状态变化。请返回上一页重试，若持续失败请联系任课教师。</p>
    <p class="tip">错误码：50000（详细堆栈只写入服务器日志，不显示在页面上）</p>
    <p><a href="${pageContext.request.contextPath}/index.jsp">返回首页</a></p>
</div>
</body>
</html>
