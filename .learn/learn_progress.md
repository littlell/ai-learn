# Learn 进度追踪

| 日期 | 领域 | 主题 | 掌握程度 | 备注 |
|------|------|------|----------|------|
| 2026-06-24 | 工程实践 — JVM/GC | ZGC vs G1 停顿时间对比（ZGCPauseDemo） | 初识 | 跑通实验，原理还模糊；下次 JVM 轮转时优先重复 ZGC 读屏障/染色指针原理 |
| 2026-06-25 | 工程实践 — Spring | Spring AOP 代理机制：JDK vs CGLIB（AopProxyDemo） | 理解 | 能解释 JDK 动态代理与 CGLIB 的字节码原理差异及 Spring 选择策略 |
| 2026-07-16 | CS基础-L2 — 数据库原理 | 联合索引最左前缀原则 | 理解 | 能通过 EXPLAIN 分析 type/key_len/ref/Extra 判断索引使用情况，理解 ref/ALL/filesort/ICP 含义，对比 MySQL 5.7 vs 8.0 优化器差异 |
| 2026-08-23 | CS基础-L2 — 数据库原理 | InnoDB 死锁与加锁顺序 | 理解 | 能提炼「加锁顺序一致性 ⇔ 死锁」核心结论，理解循环等待条件、wait-for graph 环检测与牺牲者回滚；能区分死锁与普通阻塞；实验环境 MySQL 8.4 + performance_schema.data_locks |
| 2026-11-12 | 工程实践 — 信息安全 | Vault KV 保护密钥（运维 vs Java 接入拆分） | 初识 | 跑通起 Vault/UI/curl/Java 读密钥；理解明文可见与 token TTL，Engine 粒度与生产接入（Agent/K8s）仍偏模糊；下次信息安全轮转可重复或推进 AppRole/Agent |
| 2026-12-08 | 工程实践 — Protobuf | proto3 基础消息定义 | 理解 | 能定义基础字段、repeated 列表和嵌套 message；理解字段编号在 message 内独立且不可随意复用 |
| 2026-12-08 | 工程实践 — Protobuf | protoc 生成 Java 类与序列化/反序列化 | 理解 | 能使用 protoc 生成 Java 类，使用 Builder 构造消息并完成 byte[] 序列化与反序列化；理解 proto3 默认值不编码的现象 |
| 2026-12-08 | 工程实践 — Protobuf | 字段兼容性演进：未知字段与 reserved | 理解 | 能解释新增字段的前后兼容性、未知字段处理，以及删除字段后用 reserved 防止编号和名称复用 |
| 2026-12-08 | CS基础-L2 — 数据库原理 | InnoDB MVCC：快照读与当前读 | 理解 | 能区分普通 SELECT 的快照读与 FOR UPDATE 的当前读，理解 REPEATABLE READ 事务视图及 autocommit=1 的语句级事务边界 |
| 2026-12-09 | 工程实践 — 业务架构/数据库 | 数据库唯一索引实现接口幂等 | 熟练 | 能分析唯一键防重、事务原子性、重试请求与幂等键设计；能识别语句失败不等于事务自动回滚的边界 |
| 2026-12-09 | 工程实践 — JVM/JDK 21 | 虚拟线程：高并发阻塞 I/O | 理解 | 能解释虚拟线程在阻塞 I/O 下释放载体线程、CPU 密集场景无加速，以及并发限制应加在下游稀缺资源而非池化虚拟线程 |
| 2026-12-22 | 工程实践 — 信息安全 | JAR 包签名与完整性校验（jarsigner + JarFile） | 理解 | 亲手完成 keytool/jar/jarsigner 加签与篡改验签；区分证书签名算法与 jarsigner 默认 SHA-384 摘要算法，理解 MANIFEST.MF 多文件分节与 .SF/.EC 三层校验链 |
| 2026-12-29 | CS基础-L1 — 数据结构与算法 | 位图排序（编程珠玑 Ch1 习题3 / ds_bitmap_sort_L1） | 初识 | 跑通并过代码（置位/扫位/bin 输入）；原理仍偏模糊；顺带修复 protobuf-maven-plugin 使模块可编译 |
| 2026-12-30 | CS基础-L1 — 数据结构与算法 | 位图排序（精简版 ds_bitmap_sort_L1） | 理解 | 能解释置位/扫位、`(n+63)/64` 向上取整、`word&=word-1` 清最低置位；demo 压至约 80 行；由初识经追问上调 |
| 2026-12-31 | CS基础-L1 — 数据结构与算法 | 互异随机序列 / 部分 Fisher-Yates（ds_random_k_L1） | 理解 | 能解释有序输入歪曲 Arrays.sort 计时、部分 Fisher-Yates 只洗前 k 位、j==i 为合法均匀抽样；能说明有序时 sort 变快的原因 |
| 2026-12-31 | CS基础-L1 — 数据结构与算法 | 1MB 边界多趟位图排序（ds_bitmap_1mb_L1） | 理解 | 能解释值域分窗、相对位移还原 abs、用多趟读输入换 1MB 位图上限；独立判断 abs&lt;hi 守卫冗余并删除 |
