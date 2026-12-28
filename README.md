# javaee-cd-2026-24110741092-zhumanfei

**课程设计题目：班级学生成绩管理系统**（题目编号：【以问卷星抽题确认单为准，待补】）

| 项 | 内容 |
|---|---|
| 学生 | 朱曼菲 |
| 学号 | 24110741092 |
| 班级 | 2024 级软件工程 2 班 |
| 课程 | Java EE 及高级开发课程设计 |
| 指导教师 | 骆霄 |
| 技术基线 | Java EE 8（`javax.*`）+ Tomcat 9 + JDK 8 兼容 + MySQL 8 |

> 本仓库为课程设计**唯一提交仓库**，三轮迭代均在本仓库进行，不通过附件重复上传。

## 一、技术栈

Servlet + JSP（JSTL）+ JDBC + MySQL 8 + ECharts 5.4.3 + Apache POI 5.2.5。无前端构建链，无 Spring 容器，编译产物为可直接部署的 war 包。

## 二、快速运行

### 1. 初始化数据库

```bash
mysql -u root -p < db/init.sql
```

脚本自动创建 `grade_manager` 库、5 张表和测试数据（管理员/教师/学生账号见下）。

### 2. 配置数据库连接（不要把口令写进代码）

配置优先级：**环境变量 > JVM 系统属性（-D）> 源码默认值**。

| 变量 | 含义 | 示例 |
|---|---|---|
| `GRADE_DB_URL` | JDBC 连接串 | `jdbc:mysql://127.0.0.1:3306/grade_manager?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true` |
| `GRADE_DB_USER` | 数据库账号 | `grade_app` |
| `GRADE_DB_PASSWORD` | 数据库口令 | 仅通过环境变量注入 |

推荐使用最小权限账号：

```sql
CREATE USER 'grade_app'@'localhost' IDENTIFIED BY '强口令';
GRANT SELECT,INSERT,UPDATE,DELETE ON grade_manager.* TO 'grade_app'@'localhost';
```

### 3. 编译打包与部署

Linux / macOS：

```bash
./build.sh                       # 编译 src 到 WebContent/WEB-INF/classes 并生成 GradeManager.war
cp GradeManager.war $CATALINA_BASE/webapps/
$CATALINA_BASE/bin/startup.sh
```

Windows（无 Maven 时可用 `build.bat`）或 Eclipse：新建 Dynamic Web Project（Tomcat 9），导入 `src/` 与 `WebContent/`，将 `WebContent/WEB-INF/lib/` 下 jar 加入 Build Path 后 Run on Server。

访问：`http://localhost:8080/GradeManager/`

完整故障排查见 [DEPLOY.md](DEPLOY.md)。

### 4. 测试账号

| 角色 | 用户名 | 密码 |
|---|---|---|
| 管理员 | `admin` | `123456` |
| 教师 | `teacher01` / `teacher02` | `123456` |
| 学生 | `student01` ~ `student10` | `123456` |

> 这些是初始化脚本中的演示账号。**当前密码为明文存储，属于已知安全差距**，整改计划见《架构设计说明书》第 7 节与 `AI_LOG.md`，正式部署前必须改为加盐哈希。

## 三、功能概览

- **管理员**：学生管理（新增学生自动开通登录账号）、班级管理、课程管理，并拥有教师端全部功能。
- **教师**：按班级/课程/学期/考试类型批量录入成绩；统计平均分、及格率、最高最低分与分数段；成绩预警（预警线可调，默认 60）；Excel 导出与导入。
- **学生**：查询本人成绩与班级排名、单科排名；雷达图/柱状图/成绩走势；成绩单打印（浏览器 Ctrl+P）。

## 四、目录结构

```
├── src/                    # Java 源码（按职责分包）
│   ├── entity/             # 实体：User/ClassInfo/Course/Student/Score
│   ├── dao/                # 数据访问：BaseDao 通用基类 + 各表 DAO
│   ├── servlet/            # 控制层：登录、基础数据、成绩、统计、预警、导入导出
│   ├── filter/             # 编码过滤器、登录与角色过滤器
│   ├── util/               # DBUtil、ExcelUtil
│   └── test/               # 数据库连通性测试
├── WebContent/             # JSP 页面、静态资源、WEB-INF/lib 依赖 jar
├── db/
│   └── init.sql            # 一键建库建表 + 种子数据
├── docs/
│   ├── 需求/需求规格说明书.md
│   ├── 设计/架构设计说明书.md
│   ├── 设计/数据库设计说明书.md
│   ├── 设计/接口清单.md
│   ├── 测试/测试用例清单.md
│   └── partner-deploy.md   # 搭档独立部署验证记录
├── DEPLOY.md               # 部署手册与故障分支
├── AI_LOG.md               # AI 协作记录（实质性协作逐条留痕）
└── build.sh / build.bat    # 无 IDE 一键编译脚本
```

## 五、文档索引

- [需求规格说明书 v0.1](docs/需求/需求规格说明书.md)
- [架构设计说明书 v0.1](docs/设计/架构设计说明书.md)
- [数据库设计说明书 v0.1](docs/设计/数据库设计说明书.md)
- [接口清单 v0.1](docs/设计/接口清单.md)
- [测试用例清单（待执行）](docs/测试/测试用例清单.md)
- [部署说明](DEPLOY.md)

## 六、AI 工具使用声明

本项目在开发与文档阶段使用了 AI 编程助手（代码补全、报错解释、样板代码、文档措辞润色、文档结构生成），具体实质性协作与采纳/修改情况见 [AI_LOG.md](AI_LOG.md)。核心业务规则、数据库结构与最终代码均由本人确认并可在答辩中解释；AI 未替代本人做需求取舍。

## 七、常见问题

1. **404**：页面链接需带 `${pageContext.request.contextPath}` 前缀。
2. **中文乱码**：`EncodingFilter` 统一 UTF-8；确认 IDE 与数据库均为 UTF-8。
3. **连不上数据库**：检查驱动 jar、`GRADE_DB_*` 环境变量；MySQL 8 的 JDBC URL 需带 `allowPublicKeyRetrieval=true`。
4. **图表不显示**：ECharts 走 CDN，离线环境需下载 `echarts.min.js` 放到本地并修改引用。
5. **Tomcat 10+**：本项目仅支持 Tomcat 9 与 `javax.*`；升级需整体迁移到 `jakarta.*`，不在当前基线内。
