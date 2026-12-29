/*
 * 编程珠玑 Ch1 习题3：位图排序 vs 库排序（内存充足时的 Arrays.sort）
 *
 * 假设：值域 n=10_000_000，输入含 m=1_000_000 个互异整数（范围 [0, n)）
 *
 * 编译：cd jvm/java-basics && mvn compile -q
 * 运行（从 jvm/java-basics 目录执行）：
 *   java -cp target/classes com.demo.jvm.basics.cs.algorithm.ds_bitmap_sort_L1
 * 只生成输入文件：
 *   java -cp target/classes com.demo.jvm.basics.cs.algorithm.ds_bitmap_sort_L1 gen
 * 仅排序（复用已有输入）：
 *   java -cp target/classes com.demo.jvm.basics.cs.algorithm.ds_bitmap_sort_L1 sort
 */

package com.demo.jvm.basics.cs.algorithm;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 核心直觉：值域有界且元素互异时，用「第 i 位是否出现过」代替「存整型再比较」。
 * 扫描一遍输入置位，再按位序输出，自然有序——比较排序的 log m 因子被拿掉了。
 */
public class ds_bitmap_sort_L1 {

    /** 值域上界（不含），合法整数为 [0, N) */
    static final int N = 10_000_000;
    /** 输入整数个数（互异） */
    static final int M = 1_000_000;
    /** 每个 long 存 64 个 bit */
    static final int BITS_PER_WORD = 64;

    static final Path INPUT = Path.of("target/bitmap-sort-input.bin");

    public static void main(String[] args) throws Exception {
        String mode = args.length == 0 ? "all" : args[0];

        if ("gen".equals(mode) || "all".equals(mode)) {
            generateInput();
        }
        if ("sort".equals(mode) || "all".equals(mode)) {
            if (!Files.exists(INPUT)) {
                System.err.println("缺少输入文件，请先运行 gen");
                return;
            }
            runBenchmark();
        }
    }

    // ======================== 位图原语（排序内核只依赖这里） ========================

    /** 为值域 [0, N) 分配位向量：约 N/64 个 long。 */
    static long[] newBitVector() {
        int wordCount = (N + BITS_PER_WORD - 1) / BITS_PER_WORD;
        return new long[wordCount];
    }

    /** 数值 v 落在 bits[] 的第几个 long（v / 64）。 */
    static int wordIndex(int v) {
        return v / BITS_PER_WORD;
    }

    /** 数值 v 在该 long 内的 bit 掩码（v % 64）。 */
    static long bitMask(int v) {
        return 1L << (v % BITS_PER_WORD);
    }

    /** 标记「v 出现过」。 */
    static void setPresent(long[] bits, int v) {
        bits[wordIndex(v)] |= bitMask(v);
    }

    /** 查询「v 是否已标记」。 */
    static boolean isPresent(long[] bits, int v) {
        return (bits[wordIndex(v)] & bitMask(v)) != 0;
    }

    /**
     * 按数值从小到大，把所有置位还原成整数数组。
     * 实现要点：从低 word 扫到高 word；word 内用「清最低 1」遍历置位。
     */
    static int[] toSortedArray(long[] bits, int count) {
        int[] out = new int[count];
        int writeAt = 0;

        for (int wordIdx = 0; wordIdx < bits.length; wordIdx++) {
            long word = bits[wordIdx];
            int base = wordIdx * BITS_PER_WORD; // 本 word 对应的最小数值

            while (word != 0) {
                int bit = Long.numberOfTrailingZeros(word); // 最低置位下标 0..63
                out[writeAt++] = base + bit;
                word &= word - 1; // 清掉该最低 1，继续下一个
            }
        }
        return out;
    }

    // ======================== 两种排序 ========================

    /** 位图排序：读文件 → 置位 → 按位序输出。 */
    static int[] bitmapSortFromFile(Path path) throws IOException {
        long[] bits = newBitVector();
        int count = 0;

        try (DataInputStream in = openInput(path)) {
            for (int i = 0; i < M; i++) {
                int v = in.readInt();
                if (!isPresent(bits, v)) {
                    setPresent(bits, v);
                    count++;
                }
            }
        }
        return toSortedArray(bits, count);
    }

    /** 位图排序（纯内存）：数据已在数组中。 */
    static int[] bitmapSortInMemory(int[] data) {
        long[] bits = newBitVector();
        for (int v : data) {
            setPresent(bits, v);
        }
        return toSortedArray(bits, data.length);
    }

    /** 习题1：内存充足 → 读入 + Arrays.sort。 */
    static int[] librarySortFromFile(Path path) throws IOException {
        int[] data = readAll(path);
        Arrays.sort(data);
        return data;
    }

    // ======================== 基准与校验 ========================

    static void runBenchmark() throws IOException {
        System.out.println("========== 排序对比 ==========");
        System.out.printf("n=%d, m=%d, 位图理论占用 ≈ %.2f MB (= n/8)%n%n",
                N, M, N / 8.0 / (1024 * 1024));

        TimedResult fromFileBitmap = time(() -> bitmapSortFromFile(INPUT));
        System.out.printf("[位图排序]     读文件+置位+扫位输出：%6d ms，输出 %d 个数%n",
                fromFileBitmap.millis, fromFileBitmap.value.length);

        TimedResult fromFileLib = time(() -> librarySortFromFile(INPUT));
        System.out.printf("[库排序/习题1] 读文件+Arrays.sort：  %6d ms，输出 %d 个数%n",
                fromFileLib.millis, fromFileLib.value.length);

        int[] raw = readAll(INPUT);
        int[] forBitmap = Arrays.copyOf(raw, raw.length);
        int[] forLib = Arrays.copyOf(raw, raw.length);

        TimedResult pureBitmap = time(() -> bitmapSortInMemory(forBitmap));
        long t0 = System.nanoTime();
        Arrays.sort(forLib);
        long pureLibMs = elapsedMillis(t0);

        System.out.println();
        System.out.println("---------- 纯内存内核（已读入，不含 I/O）----------");
        System.out.printf("[位图内核]     置位+扫位：  %6d ms%n", pureBitmap.millis);
        System.out.printf("[Arrays.sort]  比较排序：  %6d ms%n", pureLibMs);

        boolean same = Arrays.equals(fromFileBitmap.value, fromFileLib.value)
                && Arrays.equals(fromFileBitmap.value, pureBitmap.value)
                && Arrays.equals(fromFileLib.value, forLib);

        System.out.println();
        System.out.println(same ? "校验：结果一致 ✓" : "校验：结果不一致 ✗");
        if (same && fromFileBitmap.value.length > 0) {
            int[] sorted = fromFileBitmap.value;
            System.out.printf("样例：首=%d, 中=%d, 尾=%d%n",
                    sorted[0], sorted[sorted.length / 2], sorted[sorted.length - 1]);
        }
        System.out.println();
        System.out.println("观察提示：位图时间近似 O(n+m)，库排序 O(m log m)；");
        System.out.println("若 n 远大于 m，扫完整值域会拖慢位图；本参数 n=10m，通常位图仍有竞争力。");
    }

    // ======================== 输入生成与 I/O ========================

    /** 生成 M 个 [0, N) 内互异随机整数，二进制写入（每数 4 字节）。 */
    static void generateInput() throws IOException {
        Files.createDirectories(INPUT.getParent());
        System.out.printf("生成输入：m=%d, 值域=[0,%d), 文件=%s%n", M, N, INPUT);

        long t0 = System.nanoTime();
        int[] sample = uniqueRandomSample(M, N);
        shuffle(sample);
        writeInts(INPUT, sample);

        System.out.printf("生成完成：%.1f MB，耗时 %d ms%n%n",
                Files.size(INPUT) / (1024.0 * 1024.0), elapsedMillis(t0));
    }

    /** 拒绝采样：从 [0, universe) 抽 count 个互异整数。 */
    static int[] uniqueRandomSample(int count, int universe) {
        boolean[] seen = new boolean[universe]; // 仅造数用；排序阶段用 long[] 位图更省
        int[] sample = new int[count];
        ThreadLocalRandom rnd = ThreadLocalRandom.current();

        int filled = 0;
        while (filled < count) {
            int v = rnd.nextInt(universe);
            if (!seen[v]) {
                seen[v] = true;
                sample[filled++] = v;
            }
        }
        return sample;
    }

    /** Fisher–Yates 打乱，避免数据偏有序影响库排序观感。 */
    static void shuffle(int[] a) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (int i = a.length - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int tmp = a[i];
            a[i] = a[j];
            a[j] = tmp;
        }
    }

    static void writeInts(Path path, int[] data) throws IOException {
        try (DataOutputStream out = new DataOutputStream(
                new BufferedOutputStream(Files.newOutputStream(path)))) {
            for (int v : data) {
                out.writeInt(v);
            }
        }
    }

    static int[] readAll(Path path) throws IOException {
        int[] data = new int[M];
        try (DataInputStream in = openInput(path)) {
            for (int i = 0; i < M; i++) {
                data[i] = in.readInt();
            }
        }
        return data;
    }

    static DataInputStream openInput(Path path) throws IOException {
        return new DataInputStream(new BufferedInputStream(Files.newInputStream(path)));
    }

    // ======================== 计时小工具 ========================

    @FunctionalInterface
    interface IntArrayTask {
        int[] run() throws IOException;
    }

    static final class TimedResult {
        final int[] value;
        final long millis;

        TimedResult(int[] value, long millis) {
            this.value = value;
            this.millis = millis;
        }
    }

    static TimedResult time(IntArrayTask task) throws IOException {
        long t0 = System.nanoTime();
        int[] value = task.run();
        return new TimedResult(value, elapsedMillis(t0));
    }

    static long elapsedMillis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }
}
