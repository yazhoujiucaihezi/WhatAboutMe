-- ---------------------------------------------------------------------------
-- 追加测试学生（可重复执行）
-- 设计目标：让同一批 40 条通知在不同人身上得出不同结论，
--          覆盖「困难生 / 高绩点 / 六级有分 / 四级未过」四类分支。
-- 执行：mysql -u root -proot --default-character-set=utf8mb4 < seed-users-extra.sql
-- ---------------------------------------------------------------------------
USE `whataboutme`;

INSERT INTO `user_profile`
    (`user_code`, `name`, `enroll_year`, `college`, `major`,
     `gpa`, `gpa_rank_pct`, `is_needy`, `cet4_score`, `cet6_score`)
VALUES
    -- 大三，绩点中等，四级刚过线：用来测"排名前 30%"这类门槛的临界情况
    ('2022003', '陈默', 2022, '信息工程学院', '物联网工程', 2.80, 55, 0, 428, NULL),
    -- 大三，绩点极高但非困难生：奖学金类通知应当"因非困难生而淘汰"
    ('2023004', '赵一鸣', 2023, '机械工程学院', '机械设计制造及其自动化', 3.90, 2, 0, 610, 545),
    -- 大二，困难生 + 六级有分：几乎所有资助类通知都适用，用来测误报
    ('2024005', '孙雅', 2024, '外国语学院', '英语', 3.40, 15, 1, 580, 512),
    -- 延期毕业，四级未过、排名靠后：用来测"四级 425 以上""无不及格"这类硬条件的拦截
    ('2021006', '周航', 2021, '信息工程学院', '电子信息工程', 1.90, 88, 0, NULL, NULL)
ON DUPLICATE KEY UPDATE
    `name`       = VALUES(`name`),
    `gpa`        = VALUES(`gpa`),
    `gpa_rank_pct` = VALUES(`gpa_rank_pct`),
    `is_needy`   = VALUES(`is_needy`),
    `cet4_score` = VALUES(`cet4_score`),
    `cet6_score` = VALUES(`cet6_score`);
