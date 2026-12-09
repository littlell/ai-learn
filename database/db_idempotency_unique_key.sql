/*
 * 应用层幂等设计：数据库唯一索引防重实验（MySQL 8.4）
 *
 * 初始化（从项目根目录执行；将 <root-password> 替换为本机 MySQL root 密码）：
 *   docker exec -i dev_mysql mysql -uroot -p'<root-password>' < database/db_idempotency_unique_key.sql
 *
 * 进入客户端执行实验：
 *   docker exec -it dev_mysql mysql -uroot -p learn_idempotency
 *
 * 核心场景：
 *   下游支付/扣款接口因网络超时触发重试，同一笔业务单号 biz_order_no 被发送两次。
 *   对比：
 *     1. 仅靠「先查再插」在并发下会失效，导致重复扣款
 *     2. 通过数据库 UNIQUE KEY (biz_order_no) 兜底，同一事务内先插幂等流水再扣余额，天然防重
 */

CREATE DATABASE IF NOT EXISTS learn_idempotency;
USE learn_idempotency;

DROP TABLE IF EXISTS t_pay_record;
DROP TABLE IF EXISTS t_wallet;

-- 用户钱包表
CREATE TABLE t_wallet (
    user_id BIGINT PRIMARY KEY,
    balance INT NOT NULL
) ENGINE = InnoDB;

-- 支付流水表（biz_order_no 建唯一索引，作为幂等键）
CREATE TABLE t_pay_record (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    biz_order_no VARCHAR(64) NOT NULL,
    user_id      BIGINT NOT NULL,
    amount       INT NOT NULL,
    created_at   TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_biz_order_no (biz_order_no)
) ENGINE = InnoDB;

INSERT INTO t_wallet (user_id, balance) VALUES (1, 100);

SELECT '初始化完成' AS result;
SELECT * FROM t_wallet;

/*
 * ============================================================
 * 交互步骤（在 mysql 客户端内依次执行）
 * ============================================================
 *
 * 步骤1：模拟第一次支付请求（biz_order_no = 'ORD-20261209-001'，扣款 30）
 *   START TRANSACTION;
 *   INSERT INTO t_pay_record (biz_order_no, user_id, amount) VALUES ('ORD-20261209-001', 1, 30);
 *   UPDATE t_wallet SET balance = balance - 30 WHERE user_id = 1 AND balance >= 30;
 *   COMMIT;
 *
 *   SELECT * FROM t_wallet;      -- 预期：balance = 70
 *   SELECT * FROM t_pay_record;  -- 预期：1 条记录
 *
 * 步骤2：模拟网络超时后的「重试请求」（相同 biz_order_no = 'ORD-20261209-001'）
 *   START TRANSACTION;
 *   INSERT INTO t_pay_record (biz_order_no, user_id, amount) VALUES ('ORD-20261209-001', 1, 30);
 *   -- 预期报错：ERROR 1062 (23000): Duplicate entry 'ORD-20261209-001' for key 't_pay_record.uk_biz_order_no'
 *   -- 应用层捕获 DuplicateKeyException 后直接 ROLLBACK，并返回「已处理成功」（幂等语义）
 *   ROLLBACK;
 *
 *   SELECT * FROM t_wallet;      -- 预期：balance 仍然是 70（没有被重复扣成 40）
 *
 * 步骤3：对比「先 UPDATE 扣款，再 INSERT 流水」vs「先 INSERT 流水，再 UPDATE 扣款」
 *   -- 思考：如果把步骤1里的 INSERT 和 UPDATE 顺序反过来，
 *   --       并发重试时两个事务同时执行 UPDATE 扣款会怎样？
 *
 * 清理（收尾时执行）：
 *   DROP DATABASE IF EXISTS learn_idempotency;
 */
