/*
 * 实践：电商订单慢查询优化（MySQL 8.0）
 *
 * 覆盖知识点：
 *   实验 1：idx_user_id vs idx_created_at backward scan 对比
 *   实验 2：复合索引 idx_user_created 消除 filesort + EXPLAIN ANALYZE
 *   实验 3：性能对比（FORCE INDEX + profiling）
 *   实验 4：延迟关联（Deferred Join）减少回表
 *   实验 5：JOIN order_items 优化方案对比
 *
 * 前提：MySQL 8.0+，本地无 MySQL 时先 brew install mysql
 * 数据量：orders 100,000 行 / order_items 200,000 行
 * 运行：mysql -h127.0.0.1 -uroot -proot < database/db_optimize_order_slow_query_L3.sql
 *
 * 耗时估计：造数据 ~5s，实验 ~3s
 *
 * 注意：MySQL 8.0 优化器对 ORDER BY + LIMIT 会自动选择 idx_created_at
 *       backward scan 来避免 filesort，实验 1 用了 FORCE INDEX 来
 *       展示 idx_user_id 的最差路径
 */

CREATE DATABASE IF NOT EXISTS learn;
USE learn;
SET cte_max_recursion_depth = 500000;

-- ============================================================
-- 1. 建表（只建普通索引，模拟原题中的 idx_user_id + idx_created_at）
-- ============================================================
DROP TABLE IF EXISTS order_items;
DROP TABLE IF EXISTS orders;

CREATE TABLE orders (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     INT NOT NULL,
    order_no    VARCHAR(32) NOT NULL,
    amount      DECIMAL(10,2) NOT NULL DEFAULT 0,
    status      TINYINT NOT NULL DEFAULT 0,
    created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user_id (user_id),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB;

CREATE TABLE order_items (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id     BIGINT NOT NULL,
    product_name VARCHAR(100) NOT NULL,
    price        DECIMAL(10,2) NOT NULL,
    quantity     INT NOT NULL DEFAULT 1,
    INDEX idx_order_id (order_id)
) ENGINE=InnoDB;

-- ============================================================
-- 2. 造数据（递归 CTE，秒级）
--    25 个用户，每用户 4000 单 → idx_user_id 扫约 4000 行
-- ============================================================

-- orders
INSERT INTO orders (user_id, order_no, amount, status, created_at)
WITH RECURSIVE nums AS (
    SELECT 1 AS n
    UNION ALL
    SELECT n + 1 FROM nums WHERE n < 100000
)
SELECT
    1 + (n - 1) DIV 4000,
    CONCAT('ORD', LPAD(n, 10, '0')),
    ROUND(RAND(n) * 1000, 2),
    FLOOR(RAND(n + 100000) * 4),
    '2023-01-01' + INTERVAL FLOOR(RAND(n + 200000) * 525600) MINUTE
FROM nums;

SELECT 'orders: 100,000 rows' AS load_status;

-- order_items（每单 2 个商品）
INSERT INTO order_items (order_id, product_name, price, quantity)
WITH RECURSIVE items AS (
    SELECT 1 AS n
    UNION ALL
    SELECT n + 1 FROM items WHERE n < 200000
)
SELECT
    1 + (n - 1) DIV 2,
    CONCAT('product_', FLOOR(RAND(n + 300000) * 100) + 1),
    ROUND(RAND(n + 400000) * 500, 2),
    FLOOR(RAND(n + 500000) * 3) + 1
FROM items;

SELECT 'order_items: 200,000 rows' AS load_status;

ANALYZE TABLE orders;
ANALYZE TABLE order_items;

-- ============================================================
-- 实验 1：MySQL 8.0 优化器的选择 — idx_created_at backward scan
-- ============================================================
SELECT '' AS '';
SELECT '========== 实验 1：MySQL 8.0 优化器选择 ==========' AS '';

EXPLAIN SELECT * FROM orders WHERE user_id = 1 ORDER BY created_at DESC LIMIT 20;

SELECT '↑ 优化器未选 idx_user_id，而是选了 idx_created_at 做 Backward index scan' AS note;
SELECT 'rows 约 500（不是全表），近似于 LIMIT + filter 策略' AS note2;
SELECT 'Extra > Backward index scan：倒序扫描 B+Tree 叶子节点' AS note3;

SELECT '' AS '';
SELECT '========== 实验 1b：FORCE INDEX idx_user_id 展示最差路径 ==========' AS '';

EXPLAIN SELECT * FROM orders FORCE INDEX (idx_user_id)
WHERE user_id = 1 ORDER BY created_at DESC LIMIT 20;

SELECT '↑ USING INDEX CONDITION; USING FILESORT — 这才是原题场景' AS note;
SELECT '原因 1：idx_user_id 仅覆盖 user_id，需回表约 4000 次取 *' AS reason1;
SELECT '原因 2：created_at 不在索引中，MySQL 必须 filesort 4000 行后再取 TOP 20' AS reason2;

-- ============================================================
-- 实验 2：复合索引消除 filesort
-- ============================================================
SELECT '' AS '';
SELECT '========== 实验 2：复合索引 idx_user_created ==========' AS '';

ALTER TABLE orders ADD INDEX idx_user_created (user_id, created_at DESC);

EXPLAIN SELECT * FROM orders WHERE user_id = 1 ORDER BY created_at DESC LIMIT 20;

SELECT '↑ type=ref（精准定位），rows=4000（估算值，非实际扫描）' AS note;
SELECT '  Extra 无 filesort → 排序已走索引顺序' AS note2;
SELECT '  EXPLAIN 不体现 LIMIT 提前终止，实际只扫 20 行' AS note3;

SELECT '' AS '';

SELECT '========== EXPLAIN ANALYZE（MySQL 8.0.18+）展示真实扫描行数 ==========' AS '';

EXPLAIN ANALYZE SELECT * FROM orders WHERE user_id = 1 ORDER BY created_at DESC LIMIT 20;

SELECT '↑ actual rows=20 → 复合索引从 user_id=1 第一条开始扫，凑齐 20 即停' AS note;
SELECT '理由：user_id 等值匹配左前缀，created_at DESC 索引有序 → 0 filesort + 提前终止' AS reason;

-- ============================================================
-- 实验 3：性能对比（profiling）
-- ============================================================
SELECT '' AS '';
SELECT '========== 实验 3：性能对比 ==========' AS '';

-- 先预热
SELECT COUNT(*) INTO @dummy FROM orders WHERE user_id = 1 ORDER BY created_at DESC LIMIT 20;

SET PROFILING = 1;

-- 原始索引：强制用 idx_user_id
SELECT * FROM orders FORCE INDEX (idx_user_id)
WHERE user_id = 1 ORDER BY created_at DESC LIMIT 20;

-- 复合索引
SELECT * FROM orders
WHERE user_id = 1 ORDER BY created_at DESC LIMIT 20;

SHOW PROFILES;

SELECT '↑ 对比两个 Query 的 Duration' AS observation;
SELECT '  FORCE INDEX 版本有 filesort，复合索引版本无 filesort' AS note;
SELECT '  若差异不明显，可将数据量改大（n < 500000）或减少用户数重试' AS note2;

SET PROFILING = 0;

-- ============================================================
-- 实验 4：延迟关联（Deferred Join）— 在只有 idx_user_id 时对比
-- ============================================================
SELECT '' AS '';
SELECT '========== 实验 4：延迟关联 ==========' AS '';
SELECT '说明：临时删除复合索引，模拟只有 idx_user_id 的场景' AS desc;

DROP INDEX idx_user_created ON orders;

SELECT '--- 方式 A：SELECT * + idx_user_id（回表 4000 次 + filesort）---' AS '';
EXPLAIN ANALYZE
SELECT * FROM orders FORCE INDEX (idx_user_id)
WHERE user_id = 1 ORDER BY created_at DESC LIMIT 20;

SELECT '↑ 回表 4000 次，Extra = filesort' AS note;

SELECT '--- 方式 B：延迟关联（子查询走覆盖索引，外层回表 20 次）---' AS '';
EXPLAIN ANALYZE
SELECT o.* FROM (
    SELECT id FROM orders FORCE INDEX (idx_user_id)
    WHERE user_id = 1 ORDER BY created_at DESC LIMIT 20
) tmp
JOIN orders o ON tmp.id = o.id;

SELECT '↑ 子查询 id 在 idx_user_id 中覆盖（0 回表），外层 JOIN 仅回表 20 次' AS note;
SELECT '核心：回表从 4000 次降到 20 次，filesort 仍存在但排序 20 行 vs 4000 行' AS summary;

-- 恢复复合索引，不影响后续实验
ALTER TABLE orders ADD INDEX idx_user_created (user_id, created_at DESC);

-- ============================================================
-- 实验 5：JOIN order_items 优化
-- ============================================================
SELECT '' AS '';
SELECT '========== 实验 5：JOIN order_items ==========' AS '';

-- 原始 JOIN（先 JOIN 再 LIMIT，不精准）
SELECT '-- 原始 JOIN：先全量 JOIN 再 LIMIT --' AS '';
EXPLAIN
SELECT o.*, oi.product_name, oi.price
FROM orders o
LEFT JOIN order_items oi ON oi.order_id = o.id
WHERE o.user_id = 1
ORDER BY o.created_at DESC LIMIT 20;

-- 子查询提前 LIMIT 再 JOIN（推荐）
SELECT '-- 优化后：子查询提前 LIMIT 再 JOIN --' AS '';
EXPLAIN
SELECT o.*, oi.product_name, oi.price
FROM (
    SELECT id FROM orders
    WHERE user_id = 1 ORDER BY created_at DESC LIMIT 20
) AS tmp
JOIN orders o ON tmp.id = o.id
LEFT JOIN order_items oi ON oi.order_id = o.id;

SELECT '↑ 子查询先 LIMIT 20 → 外层只 JOIN 20 行 → 回表 + order_items 关联仅 20 次' AS observation;

-- ============================================================
-- 清理
-- ============================================================
SELECT '' AS '';
SELECT '========== 清理测试数据 ==========' AS '';

DROP TABLE IF EXISTS order_items;
DROP TABLE IF EXISTS orders;

SELECT '完成' AS done;
