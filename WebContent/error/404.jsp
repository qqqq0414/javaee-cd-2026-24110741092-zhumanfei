<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <title>页面不存在</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>
<div class="card" style="margin-top:60px">
    <h3>页面不存在</h3>
    <p>你访问的地址没有对应的页面，可能是链接过期或手误输入。</p>
    <p class="tip">错误码：40401</p>
    <p><a href="${pageContext.request.contextPath}/index.jsp">返回首页</a></p>
</div>
</body>
</html>
