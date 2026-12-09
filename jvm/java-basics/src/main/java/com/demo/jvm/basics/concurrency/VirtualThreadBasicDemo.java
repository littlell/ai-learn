package com.demo.jvm.basics.concurrency;

import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/*
 * 编译：cd jvm/java-basics && javac -d target/classes src/main/java/com/demo/jvm/basics/concurrency/VirtualThreadBasicDemo.java
 * 运行（从 jvm/java-basics 目录执行）：
 *   java -cp target/classes com.demo.jvm.basics.concurrency.VirtualThreadBasicDemo
 */
public class VirtualThreadBasicDemo {

    private static final int TASK_COUNT = 2000;
    private static final int IO_DELAY_MS = 200;

    public static void main(String[] args) {
        System.out.printf("模拟 %d 个耗时 %dms 的阻塞 I/O 任务（如 RPC / DB 查询）%n%n", TASK_COUNT, IO_DELAY_MS);

        // 1. 平台线程池（受限于 OS 线程成本，通常池大小有限，这里用 100）
        long platformMs = runBenchmark("平台线程池 (FixedThreadPool=100)",
                Executors.newFixedThreadPool(100), false);

        // 2. JDK 21 虚拟线程（每任务一个虚拟线程，阻塞时自动挂起释放载体线程）
        long virtualMs = runBenchmark("虚拟线程 (newVirtualThreadPerTaskExecutor)",
                Executors.newVirtualThreadPerTaskExecutor(), true);

        System.out.printf("%n结论：虚拟线程耗时 %dms vs 平台线程池 %dms（提速约 %.1f 倍）%n",
                virtualMs, platformMs, (double) platformMs / Math.max(1, virtualMs));
    }

    private static long runBenchmark(String label, ExecutorService executor, boolean printSample) {
        long start = System.nanoTime();
        AtomicInteger printed = new AtomicInteger(0);

        // try-with-resources 会自动调用 executor.close()，等待所有已提交任务完成
        try (executor) {
            for (int i = 0; i < TASK_COUNT; i++) {
                executor.submit(() -> {
                    if (printSample && printed.incrementAndGet() <= 3) {
                        System.out.println("  [采样] " + Thread.currentThread());
                    }
                    try {
                        Thread.sleep(Duration.ofMillis(IO_DELAY_MS));
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
            }
        }

        long costMs = (System.nanoTime() - start) / 1_000_000;
        System.out.printf("[%s] 完成 %d 个任务，耗时: %d ms%n", label, TASK_COUNT, costMs);
        return costMs;
    }
}
