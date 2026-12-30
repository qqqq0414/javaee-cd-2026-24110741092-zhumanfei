-- ============================================
-- 增量迁移脚本 v1 -> v2（第二轮整改 G2/G6）
-- 适用：已经用旧版 db/init.sql 建过库、库里已有数据的机器。
-- 新装环境直接用 db/init.sql 即可，不需要执行本脚本。
--
-- 内容：
--   1. 检查并清理孤儿数据（外键加不上，基本都是这里的历史脏数据）
--   2. 补 6 个外键约束（已存在则跳过，可重复执行）
--   3. 把 13 个演示账号的口令刷成 PBKDF2 哈希（口令仍是 123456）
--   4. 验证：外键数量、口令格式
-- 说明：真实业务账号的口令无法在 SQL 里做 PBKDF2，登录成功时应用会自动把
--       明文就地升级为哈希（LoginServlet + PasswordUtil.needsUpgrade），无需离线刷库。
-- ============================================

-- ---------- 0. 执行前请先备份 ----------
-- mysqldump -u root -p grade_manager > grade_manager_v1_backup.sql

USE grade_manager;

-- ---------- 1. 孤儿数据检查（下面每条 SELECT 都应返回 0 行，否则先修数据） ----------
SELECT 'class_info.teacher_id 指向不存在的用户' AS problem, c.id
FROM class_info c LEFT JOIN user u ON c.teacher_id = u.id
WHERE c.teacher_id IS NOT NULL AND u.id IS NULL;

SELECT 'course.teacher_id 指向不存在的用户' AS problem, cu.id
FROM course cu LEFT JOIN user u ON cu.teacher_id = u.id
WHERE cu.teacher_id IS NOT NULL AND u.id IS NULL;

SELECT 'student.class_id 指向不存在的班级' AS problem, s.id
FROM student s LEFT JOIN class_info c ON s.class_id = c.id
WHERE c.id IS NULL;

SELECT 'student.user_id 指向不存在的账号' AS problem, s.id
FROM student s LEFT JOIN user u ON s.user_id = u.id
WHERE s.user_id IS NOT NULL AND u.id IS NULL;

SELECT 'score.student_id 指向不存在的学生' AS problem, sc.id
FROM score sc LEFT JOIN student s ON sc.student_id = s.id
WHERE s.id IS NULL;

SELECT 'score.course_id 指向不存在的课程' AS problem, sc.id
FROM score sc LEFT JOIN course cu ON sc.course_id = cu.id
WHERE cu.id IS NULL;

-- 若上面对应结果不为空，按下面示例清理（示例：孤儿成绩、孤儿学生）
-- DELETE FROM score WHERE student_id NOT IN (SELECT id FROM student);
-- DELETE FROM score WHERE course_id NOT IN (SELECT id FROM course);
-- DELETE FROM student WHERE class_id NOT IN (SELECT id FROM class_info);
-- UPDATE student SET user_id = NULL WHERE user_id NOT IN (SELECT id FROM user);

-- ---------- 2. 补外键（幂等：已存在则跳过） ----------
DROP PROCEDURE IF EXISTS add_fk_if_missing;

DELIMITER $$
CREATE PROCEDURE add_fk_if_missing(
    IN p_table VARCHAR(64), IN p_name VARCHAR(64), IN p_ddl TEXT)
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.TABLE_CONSTRAINTS
                   WHERE CONSTRAINT_SCHEMA = DATABASE()
                     AND TABLE_NAME = p_table
                     AND CONSTRAINT_NAME = p_name
                     AND CONSTRAINT_TYPE = 'FOREIGN KEY') THEN
        SET @ddl = CONCAT('ALTER TABLE `', p_table, '` ADD CONSTRAINT `', p_name, '` ', p_ddl);
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

CALL add_fk_if_missing('class_info', 'fk_class_teacher',
    'FOREIGN KEY (teacher_id) REFERENCES user (id) ON DELETE SET NULL ON UPDATE CASCADE');
CALL add_fk_if_missing('course', 'fk_course_teacher',
    'FOREIGN KEY (teacher_id) REFERENCES user (id) ON DELETE SET NULL ON UPDATE CASCADE');
CALL add_fk_if_missing('student', 'fk_student_class',
    'FOREIGN KEY (class_id) REFERENCES class_info (id) ON DELETE RESTRICT ON UPDATE CASCADE');
CALL add_fk_if_missing('student', 'fk_student_user',
    'FOREIGN KEY (user_id) REFERENCES user (id) ON DELETE SET NULL ON UPDATE CASCADE');
CALL add_fk_if_missing('score', 'fk_score_student',
    'FOREIGN KEY (student_id) REFERENCES student (id) ON DELETE CASCADE ON UPDATE CASCADE');
CALL add_fk_if_missing('score', 'fk_score_course',
    'FOREIGN KEY (course_id) REFERENCES course (id) ON DELETE CASCADE ON UPDATE CASCADE');

DROP PROCEDURE add_fk_if_missing;

-- 口令列需要容纳完整哈希串
ALTER TABLE user MODIFY password VARCHAR(255) NOT NULL COMMENT '口令的PBKDF2哈希(pbkdf2$sha256$迭代$盐$摘要), 禁止存明文';

-- 统计查询用的组合索引（重复执行会报 1061，可忽略）
-- CREATE INDEX idx_score_course_term ON score (course_id, term, exam_type);

-- ---------- 3. 演示账号口令 -> PBKDF2 哈希（登录口令仍是 123456） ----------
UPDATE user SET password = 'pbkdf2$sha256$120000$X0MgHGoXff36jCD2qfr/Gw==$uzRu63glwkk++NnKTgE/ss0hTKNIQwN5TqFnFQvW/CA=' WHERE username = 'admin';
UPDATE user SET password = 'pbkdf2$sha256$120000$iQPSbymuc3n6UTnGSPiA8g==$kzq40Ww4Qc9R5GzhE7Av/rO3aPH5Sq3QpqsYMUd2etI=' WHERE username = 'teacher01';
UPDATE user SET password = 'pbkdf2$sha256$120000$hU4JADjlmYF1HrljJ8T0yg==$Z5gEqbQEn+zCn1MS7UcuQkN1fsfNCzumNUxjEsP8ld4=' WHERE username = 'teacher02';
UPDATE user SET password = 'pbkdf2$sha256$120000$THi/FxyasjKdXSl0PJpXfA==$bDMWQK5oXd/hosQZXhEEnVT8clWd+bKBq8szKFsNU48=' WHERE username = 'student01';
UPDATE user SET password = 'pbkdf2$sha256$120000$eUQ2PzXYMW78zcT/RdaR4w==$Lag7bzvp9AoSRhlgmT9S7t1FicA8RGQpuqCojrerwC4=' WHERE username = 'student02';
UPDATE user SET password = 'pbkdf2$sha256$120000$bZ3hv4CvaonaHsHlvBoRpw==$DENBPtytGfEbUwt3byFMjasmk86AtAO6Cx/QWMUiKcM=' WHERE username = 'student03';
UPDATE user SET password = 'pbkdf2$sha256$120000$6G4k2OxNpUjbHi0j7FYDAA==$gKYE3iiNwkFI1cyPxjxYZJ8aXRrQKtEy5H/+EEjpcYk=' WHERE username = 'student04';
UPDATE user SET password = 'pbkdf2$sha256$120000$BjHYTkTPgf34gSVADAGdNQ==$JwmliTNZUxsvbIKTDf8G0jgD8c1gDox2lXOueCvPbYI=' WHERE username = 'student05';
UPDATE user SET password = 'pbkdf2$sha256$120000$BOnlInEZUQSiw+Vton4g3g==$PeWZ055FJy9Ohfmn/judMXEHa+Px09i9SikniCLkioA=' WHERE username = 'student06';
UPDATE user SET password = 'pbkdf2$sha256$120000$lsfzALOVgcLBWgQrecwg9g==$+1YccnLoCQlDaXhusVlxeTm6KFqr7WDhRuS1szWY7cM=' WHERE username = 'student07';
UPDATE user SET password = 'pbkdf2$sha256$120000$6jW42kDs6apV6y4gNrerHA==$GOyxEJ6FOsowH/jYzKfB9BfCH0vmVy0whsccFACr7XM=' WHERE username = 'student08';
UPDATE user SET password = 'pbkdf2$sha256$120000$4Zbw9VBZ4odOEoHz7s1qsg==$8vYjATy6YbSJ8Bqe/1KpVBFFf5rjgrWd34A5D7mfKpA=' WHERE username = 'student09';
UPDATE user SET password = 'pbkdf2$sha256$120000$16nwOJWOARY7Ypebmz2Jbg==$cIHR1Eyylq7p1L9AoY9BEBF5wyFw5UDSiC9O654eujU=' WHERE username = 'student10';

-- ---------- 4. 验证 ----------
SELECT COUNT(*) AS fk_count FROM information_schema.REFERENTIAL_CONSTRAINTS
WHERE CONSTRAINT_SCHEMA = 'grade_manager';

SELECT username, role,
       CASE WHEN password LIKE 'pbkdf2$%' THEN '已哈希' ELSE '仍是明文' END AS password_state
FROM user ORDER BY id;
