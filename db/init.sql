-- ============================================
-- 班级学生成绩管理系统  数据库初始化脚本
-- 执行方式: 打开MySQL命令行或Navicat, 粘贴全部执行
-- 应用连接配置: 见 DEPLOY.md 第四节 (环境变量 GRADE_DB_URL / USER / PASSWORD)
--
-- 第二轮整改（对应评语 G2/G6）：
--   * 补齐 6 个外键约束（ON DELETE RESTRICT / SET NULL），不再依赖“删除顺序”保证一致性；
--   * 口令列改为存 PBKDF2 哈希（pbkdf2$sha256$120000$盐$摘要），脚本中的种子账号口令均为 123456 的哈希；
--   * 已存在的旧库请改用 db/migrate_v2.sql 增量迁移，不要重跑本脚本（会 DROP DATABASE）。
-- ============================================

-- 1. 创建数据库 (utf8mb4支持中文和emoji)
DROP DATABASE IF EXISTS grade_manager;
CREATE DATABASE grade_manager DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE grade_manager;

-- 2. 用户表 (管理员/教师/学生 统一登录)
CREATE TABLE user (
  id         INT PRIMARY KEY AUTO_INCREMENT,
  username   VARCHAR(50)  NOT NULL UNIQUE COMMENT '登录名',
  password   VARCHAR(255) NOT NULL COMMENT '口令的PBKDF2哈希(pbkdf2$sha256$迭代$盐$摘要), 禁止存明文',
  role       VARCHAR(20)  NOT NULL COMMENT '角色: admin/teacher/student',
  real_name  VARCHAR(50)  NOT NULL COMMENT '真实姓名',
  CONSTRAINT chk_user_role CHECK (role IN ('admin','teacher','student'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 3. 班级表
CREATE TABLE class_info (
  id         INT PRIMARY KEY AUTO_INCREMENT,
  class_name VARCHAR(50) NOT NULL UNIQUE COMMENT '班级名,如: 软工2301班',
  teacher_id INT COMMENT '班主任(关联user表教师id)',
  CONSTRAINT fk_class_teacher FOREIGN KEY (teacher_id) REFERENCES user (id)
      ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 4. 课程表
CREATE TABLE course (
  id          INT PRIMARY KEY AUTO_INCREMENT,
  course_name VARCHAR(50) NOT NULL UNIQUE COMMENT '课程名,如: Java程序设计',
  teacher_id  INT COMMENT '授课教师(关联user表教师id)',
  CONSTRAINT fk_course_teacher FOREIGN KEY (teacher_id) REFERENCES user (id)
      ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 5. 学生表
CREATE TABLE student (
  id         INT PRIMARY KEY AUTO_INCREMENT,
  student_no VARCHAR(20) NOT NULL UNIQUE COMMENT '学号',
  name       VARCHAR(50) NOT NULL COMMENT '姓名',
  class_id   INT NOT NULL COMMENT '所属班级id',
  user_id    INT COMMENT '登录账号id(关联user表)',
  CONSTRAINT fk_student_class FOREIGN KEY (class_id) REFERENCES class_info (id)
      ON DELETE RESTRICT ON UPDATE CASCADE,
  CONSTRAINT fk_student_user FOREIGN KEY (user_id) REFERENCES user (id)
      ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 6. 成绩表 (一个学生+一门课+学期+考试类型 唯一)
CREATE TABLE score (
  id         INT PRIMARY KEY AUTO_INCREMENT,
  student_id INT NOT NULL COMMENT '学生id',
  course_id  INT NOT NULL COMMENT '课程id',
  term       VARCHAR(20) NOT NULL COMMENT '学期,如: 2025-2026-1',
  exam_type  VARCHAR(20) NOT NULL DEFAULT '期末' COMMENT '考试类型: 期中/期末',
  score      DECIMAL(5,1) COMMENT '成绩0-100,空表示缺考',
  UNIQUE KEY uk_score (student_id, course_id, term, exam_type),
  KEY idx_score_course_term (course_id, term, exam_type),
  CONSTRAINT fk_score_student FOREIGN KEY (student_id) REFERENCES student (id)
      ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_score_course FOREIGN KEY (course_id) REFERENCES course (id)
      ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT chk_score_range CHECK (score IS NULL OR (score >= 0 AND score <= 100))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ============================================
-- 3. 初始测试数据
-- ============================================

-- 账号: 管理员admin / 教师teacher01、teacher02 / 学生student01~student10
-- 口令统一为 123456，但每行存的是各自独立随机盐的 PBKDF2-SHA256 哈希（120000 次迭代），
-- 同一口令在库中不会出现相同哈希。首次登录后可通过“修改密码”页面更换。
INSERT INTO user (username, password, role, real_name) VALUES
('admin',     'pbkdf2$sha256$120000$X0MgHGoXff36jCD2qfr/Gw==$uzRu63glwkk++NnKTgE/ss0hTKNIQwN5TqFnFQvW/CA=', 'admin',   '系统管理员'),
('teacher01', 'pbkdf2$sha256$120000$iQPSbymuc3n6UTnGSPiA8g==$kzq40Ww4Qc9R5GzhE7Av/rO3aPH5Sq3QpqsYMUd2etI=', 'teacher', '王老师'),
('teacher02', 'pbkdf2$sha256$120000$hU4JADjlmYF1HrljJ8T0yg==$Z5gEqbQEn+zCn1MS7UcuQkN1fsfNCzumNUxjEsP8ld4=', 'teacher', '李老师'),
('student01', 'pbkdf2$sha256$120000$THi/FxyasjKdXSl0PJpXfA==$bDMWQK5oXd/hosQZXhEEnVT8clWd+bKBq8szKFsNU48=', 'student', '张三'),
('student02', 'pbkdf2$sha256$120000$eUQ2PzXYMW78zcT/RdaR4w==$Lag7bzvp9AoSRhlgmT9S7t1FicA8RGQpuqCojrerwC4=', 'student', '李四'),
('student03', 'pbkdf2$sha256$120000$bZ3hv4CvaonaHsHlvBoRpw==$DENBPtytGfEbUwt3byFMjasmk86AtAO6Cx/QWMUiKcM=', 'student', '王五'),
('student04', 'pbkdf2$sha256$120000$6G4k2OxNpUjbHi0j7FYDAA==$gKYE3iiNwkFI1cyPxjxYZJ8aXRrQKtEy5H/+EEjpcYk=', 'student', '赵六'),
('student05', 'pbkdf2$sha256$120000$BjHYTkTPgf34gSVADAGdNQ==$JwmliTNZUxsvbIKTDf8G0jgD8c1gDox2lXOueCvPbYI=', 'student', '钱七'),
('student06', 'pbkdf2$sha256$120000$BOnlInEZUQSiw+Vton4g3g==$PeWZ055FJy9Ohfmn/judMXEHa+Px09i9SikniCLkioA=', 'student', '孙八'),
('student07', 'pbkdf2$sha256$120000$lsfzALOVgcLBWgQrecwg9g==$+1YccnLoCQlDaXhusVlxeTm6KFqr7WDhRuS1szWY7cM=', 'student', '周九'),
('student08', 'pbkdf2$sha256$120000$6jW42kDs6apV6y4gNrerHA==$GOyxEJ6FOsowH/jYzKfB9BfCH0vmVy0whsccFACr7XM=', 'student', '吴十'),
('student09', 'pbkdf2$sha256$120000$4Zbw9VBZ4odOEoHz7s1qsg==$8vYjATy6YbSJ8Bqe/1KpVBFFf5rjgrWd34A5D7mfKpA=', 'student', '郑一'),
('student10', 'pbkdf2$sha256$120000$16nwOJWOARY7Ypebmz2Jbg==$cIHR1Eyylq7p1L9AoY9BEBF5wyFw5UDSiC9O654eujU=', 'student', '冯二');

-- 班级 (班主任teacher01=2, teacher02=3)
INSERT INTO class_info (class_name, teacher_id) VALUES
('软工2301班', 2),
('软工2302班', 3);

-- 课程 (授课教师)
INSERT INTO course (course_name, teacher_id) VALUES
('Java程序设计', 2),
('数据库原理',   2),
('数据结构',     3),
('操作系统',     3);

-- 学生 (学号 -> 登录账号 student01~student10)
INSERT INTO student (student_no, name, class_id, user_id) VALUES
('20230101', '张三', 1, 4),
('20230102', '李四', 1, 5),
('20230103', '王五', 1, 6),
('20230104', '赵六', 1, 7),
('20230105', '钱七', 1, 8),
('20230106', '孙八', 1, 9),
('20230201', '周九', 2, 10),
('20230202', '吴十', 2, 11),
('20230203', '郑一', 2, 12),
('20230204', '冯二', 2, 13);

-- 成绩 (2025-2026-1学期 期末, 覆盖各分数段便于看统计效果)
INSERT INTO score (student_id, course_id, term, exam_type, score) VALUES
-- Java程序设计 (课程1)
(1,1,'2025-2026-1','期末',95.0),(2,1,'2025-2026-1','期末',88.0),
(3,1,'2025-2026-1','期末',76.5),(4,1,'2025-2026-1','期末',61.0),
(5,1,'2025-2026-1','期末',52.0),(6,1,'2025-2026-1','期末',45.5),
(7,1,'2025-2026-1','期末',90.0),(8,1,'2025-2026-1','期末',83.0),
(9,1,'2025-2026-1','期末',70.0),(10,1,'2025-2026-1','期末',58.0),
-- 数据库原理 (课程2)
(1,2,'2025-2026-1','期末',92.0),(2,2,'2025-2026-1','期末',85.0),
(3,2,'2025-2026-1','期末',79.0),(4,2,'2025-2026-1','期末',66.0),
(5,2,'2025-2026-1','期末',60.0),(6,2,'2025-2026-1','期末',49.0),
(7,2,'2025-2026-1','期末',88.5),(8,2,'2025-2026-1','期末',82.0),
(9,2,'2025-2026-1','期末',74.0),(10,2,'2025-2026-1','期末',59.5),
-- 数据结构 (课程3)
(1,3,'2025-2026-1','期末',89.0),(2,3,'2025-2026-1','期末',91.0),
(3,3,'2025-2026-1','期末',72.0),(4,3,'2025-2026-1','期末',64.5),
(5,3,'2025-2026-1','期末',55.0),(6,3,'2025-2026-1','期末',38.0),
(7,3,'2025-2026-1','期末',87.0),(8,3,'2025-2026-1','期末',80.0),
(9,3,'2025-2026-1','期末',68.0),(10,3,'2025-2026-1','期末',57.0),
-- 操作系统 (课程4)
(1,4,'2025-2026-1','期末',93.0),(2,4,'2025-2026-1','期末',84.0),
(3,4,'2025-2026-1','期末',77.0),(4,4,'2025-2026-1','期末',63.0),
(5,4,'2025-2026-1','期末',51.0),(6,4,'2025-2026-1','期末',44.0),
(7,4,'2025-2026-1','期末',86.0),(8,4,'2025-2026-1','期末',79.5),
(9,4,'2025-2026-1','期末',72.0),(10,4,'2025-2026-1','期末',60.0);

-- 期中成绩 (给走势曲线准备第二组数据)
INSERT INTO score (student_id, course_id, term, exam_type, score) VALUES
(1,1,'2025-2026-1','期中',78.0),(2,1,'2025-2026-1','期中',70.0),
(3,1,'2025-2026-1','期中',65.0),(4,1,'2025-2026-1','期中',55.0),
(5,1,'2025-2026-1','期中',48.0),(6,1,'2025-2026-1','期中',40.0),
(7,1,'2025-2026-1','期中',82.0),(8,1,'2025-2026-1','期中',75.0),
(9,1,'2025-2026-1','期中',66.0),(10,1,'2025-2026-1','期中',52.0);

-- 验证: 各表行数 + 外键数量
SELECT 'user' AS tbl, COUNT(*) AS cnt FROM user
UNION ALL SELECT 'class_info', COUNT(*) FROM class_info
UNION ALL SELECT 'course', COUNT(*) FROM course
UNION ALL SELECT 'student', COUNT(*) FROM student
UNION ALL SELECT 'score', COUNT(*) FROM score;

SELECT COUNT(*) AS fk_count FROM information_schema.REFERENTIAL_CONSTRAINTS
WHERE CONSTRAINT_SCHEMA = 'grade_manager';
