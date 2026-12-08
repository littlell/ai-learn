/*
 * InnoDB MVCC 快照读实验（MySQL 8.4，REPEATABLE READ）
 *
 * 初始化（从项目根目录执行；将 <root-password> 替换为本机 MySQL root 密码）：
 *   docker exec -i dev_mysql mysql -uroot -p'<root-password>' < database/db_mvcc_snapshot_read_L2.sql
 *
 * 打开两个终端，分别连接：
 *   docker exec -it dev_mysql mysql -uroot -p learn_mvcc
 *
 * 本实验只观察一个核心差异：
 *   普通 SELECT      = 快照读，读取事务视图中的版本，不等待其他事务提交
 *   SELECT ... FOR UPDATE = 当前读，读取最新已提交版本，并申请锁
 */

CREATE DATABASE IF NOT EXISTS learn_mvcc;
USE learn_mvcc;

DROP TABLE IF EXISTS mvcc_demo;
CREATE TABLE mvcc_demo (
    id      INT PRIMARY KEY,
    balance INT NOT NULL
) ENGINE = InnoDB;

INSERT INTO mvcc_demo (id, balance) VALUES (1, 100);

SELECT '初始化完成' AS result;
SELECT * FROM mvcc_demo;

/*
 * ============================================================
 * 交互步骤：Terminal A                          Terminal B
 * ============================================================
 *
 * A 步骤1：创建事务并建立快照
 *   SET SESSION TRANSACTION ISOLATION LEVEL REPEATABLE READ;
 *   START TRANSACTION;
 *   SELECT * FROM mvcc_demo WHERE id = 1;
 *   -- 预期：balance = 100
 *
 * B 步骤2：修改并提交
 *   SET SESSION TRANSACTION ISOLATION LEVEL REPEATABLE READ;
 *   START TRANSACTION;
 *   UPDATE mvcc_demo SET balance = 200 WHERE id = 1;
 *   COMMIT;
 *
 * A 步骤3：普通查询仍读取旧版本
 *   SELECT * FROM mvcc_demo WHERE id = 1;
 *   -- 预期：balance = 100
 *   -- 这是快照读：A 的 Read View 仍认为 B 提交的新版本不可见
 *
 * A 步骤4：当前读读取最新版本
 *   SELECT * FROM mvcc_demo WHERE id = 1 FOR UPDATE;
 *   -- 预期：balance = 200
 *   -- 这是当前读：读取最新已提交版本，并取得该行的锁
 *
 * A 步骤5：提交后重新建立事务视图
 *   COMMIT;
 *   START TRANSACTION;
 *   SELECT * FROM mvcc_demo WHERE id = 1;
 *   -- 预期：balance = 200
 *   COMMIT;
 *
 * 清理（实验结束后执行）：
 *   DROP DATABASE learn_mvcc;
 */
