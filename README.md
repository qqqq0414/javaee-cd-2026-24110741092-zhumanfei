# javaee-cd-2026-24110741092-zhumanfei

**课程设计题目：班级学生成绩管理系统**（题目编号：【待补：问卷星抽题编号】）

| 项 | 内容 |
|---|---|
| 学生 | 朱曼菲 |
| 学号 | 24110741092 |
| 班级 | 2024 级软件工程 2 班 |
| 课程 | Java EE 及高级开发课程设计 |
| 指导教师 | 骆霄 |
| 技术基线 | Java EE 8（`javax.*`）+ Tomcat 9 + JDK 8 兼容 + MySQL 8 |

> 本仓库为课程设计**唯一提交仓库**，三轮迭代均在本仓库进行，不通过附件重复上传。
>
> **第二轮迭代（2026-12-30）**：按自查差距 G1–G6 完成整改——外键 + 事务、唯一约束冲突友好提示、非法成绩逐条回显、教师/学生行级权限、预警口径说明、密码 PBKDF2 哈希与改密页。整改明细见 [AI_LOG.md](AI_LOG.md) 的 2026-12-30 条目与各文档 v0.2。
>
> **第三批迭代（2026-12-30，按第 2 版评语）**：抽题编号位补齐（见上方与需求文档首页表）、需求文档用例模型改为含前置/主流程/异常/后置的完整用例表（UC-01~UC-11）、架构文档增加“异常处理路径”章节、`util/ErrorCode` + `util/ErrorResponder` 统一错误码与错误输出、`web.xml` 全局 404/500 错误页、测试用例补 23 条边界用例。详见各文档 v0.3。

## 一、技术栈

Servlet + JSP（JSTL）+ JDBC + MySQL 5.7/8 + ECharts 5.4.3 + Apache POI 5.2.5。无前端构建链，无 Spring 容器，编译产物为可直接部署的 war 包。密码使用 JDK 自带 PBKDF2WithHmacSHA256，不引入额外依赖。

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

> 这些是初始化脚本中的演示账号。**口令在库中以 PBKDF2-SHA256 哈希存储（每人独立随机盐），仓库和 SQL 里都没有明文**；登录页上写的 `123456` 只是演示口令。改密码入口：首页右上角“修改密码”（`/password`），要求 ≥8 位且不能全是数字。
>
> 已有旧库升级：先执行 `db/migrate_v2.sql`（幂等补外键、扩宽密码列、刷新哈希），不需要重建库。

### 5. 第二轮新增/变更的代码位置

| 内容 | 位置 |
|---|---|
| 事务模板 | `src/util/DBUtil.java`（`inTransaction`，DAO 全部提供 `Connection` 重载） |
| 行级权限 | `src/service/AccessControl.java` |
| 业务/事务编排 | `src/service/{StudentService,ClassService,CourseService,ScoreService}.java` |
| 成绩校验规则 | `src/util/ScoreRules.java` |
| 密码哈希/强度/惰性升级 | `src/util/PasswordUtil.java` |
| 数据库错误翻译 | `src/util/DbErrors.java` |
| 改密 | `src/servlet/ChangePasswordServlet.java`、`WebContent/jsp/password.jsp` |
| 统一错误码枚举 | `src/util/ErrorCode.java`（40100/40300/40001/40901/40902/50000，含 MySQL 1062/1451/1452/1406 归类） |
| 统一错误输出 | `src/util/ErrorResponder.java`（`page()` 中文错误页 / `json()` 数据接口 / `classify()` 异常归类） |
| 全局错误页 | `WebContent/WEB-INF/web.xml` 的 `<error-page>` → `WebContent/error/404.jsp`、`error/500.jsp`（`LoginFilter` 放行 `/error/`） |
| 提交与审查方式 | 本轮起约定：功能改动走 `feature/*` 分支 → PR → 合并 `main`（详见 AI_LOG.md “五、提交与评审约定”） |


## 三、功能概览

- **管理员**：学生管理（新增学生自动开通登录账号）、班级管理、课程管理，并拥有教师端全部功能。
- **教师**：按班级/课程/学期/考试类型批量录入成绩；统计平均分、及格率、最高最低分与分数段；成绩预警（预警线可调，默认 60）；Excel 导出与导入。
- **学生**：查询本人成绩与班级排名、单科排名；雷达图/柱状图/成绩走势；成绩单打印（浏览器 Ctrl+P）。
- **所有角色**：首页“修改密码”，原密码校验 + 新密码强度校验，写入 PBKDF2 哈希。

## 四、目录结构

```
├── src/                    # Java 源码（按职责分包）
│   ├── entity/             # 实体：User/ClassInfo/Course/Student/Score
│   ├── dao/                # 数据访问：BaseDao 通用基类 + 各表 DAO（支持 Connection 重载）
│   ├── service/            # 业务层：AccessControl + 班级/课程/学生/成绩 Service（事务边界）
│   ├── servlet/            # 控制层：登录、改密、基础数据、成绩、统计、预警、导入导出
│   ├── filter/             # 编码过滤器、登录与角色过滤器
│   ├── util/               # DBUtil、ExcelUtil、ScoreRules、PasswordUtil、DbErrors、ErrorCode、ErrorResponder
│   └── test/               # 数据库连通性测试
├── WebContent/             # JSP 页面、error/（404、500 全局错误页）、静态资源、WEB-INF/lib 依赖 jar
├── db/
│   ├── init.sql            # 一键建库建表（含 6 个外键）+ 种子数据
│   └── migrate_v2.sql      # 老库增量升级：补外键、扩宽密码列、刷新哈希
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

- [需求规格说明书 v0.3](docs/需求/需求规格说明书.md)
- [架构设计说明书 v0.3](docs/设计/架构设计说明书.md)
- [数据库设计说明书 v0.2](docs/设计/数据库设计说明书.md)
- [接口清单 v0.3](docs/设计/接口清单.md)
- [测试用例清单（第二轮 + 第三批边界用例已执行）](docs/测试/测试用例清单.md)
- [部署说明](DEPLOY.md)

## 六、AI 工具使用声明

本项目在开发与文档阶段使用了 AI 编程助手（代码补全、报错解释、样板代码、文档措辞润色、文档结构生成），具体实质性协作与采纳/修改情况见 [AI_LOG.md](AI_LOG.md)。核心业务规则、数据库结构与最终代码均由本人确认并可在答辩中解释；AI 未替代本人做需求取舍。

## 七、常见问题

1. **404**：页面链接需带 `${pageContext.request.contextPath}` 前缀。
2. **中文乱码**：`EncodingFilter` 统一 UTF-8；确认 IDE 与数据库均为 UTF-8。
3. **连不上数据库**：检查驱动 jar、`GRADE_DB_*` 环境变量；MySQL 8 的 JDBC URL 需带 `allowPublicKeyRetrieval=true`。
4. **图表不显示**：ECharts 走 CDN，离线环境需下载 `echarts.min.js` 放到本地并修改引用。
5. **Tomcat 10+**：本项目仅支持 Tomcat 9 与 `javax.*`；升级需整体迁移到 `jakarta.*`，不在当前基线内。
