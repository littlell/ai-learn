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

    static final int N = 10_000_000;   // 值域上界（不含）
    static final int M = 1_000_000;    // 输入整数个数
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

    /** 生成 M 个 [0, N) 内互异随机整数，二进制写入（每数 4 字节）。 */
    static void generateInput() throws IOException {
        Files.createDirectories(INPUT.getParent());
        System.out.printf("生成输入：m=%d, 值域=[0,%d), 文件=%s%n", M, N, INPUT);

        // Fisher–Yates 思想的「部分洗牌」：先填 0..N-1，再只洗前 M 个位置
        // 为省内存：用 Hash 探测式采样，直到凑满 M 个（对 M=N/10 足够快）
        boolean[] seen = new boolean[N]; // 仅生成阶段用；排序阶段位图更省
        int[] sample = new int[M];
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        long t0 = System.nanoTime();
        int filled = 0;
        while (filled < M) {
            int v = rnd.nextInt(N);
            if (!seen[v]) {
                seen[v] = true;
                sample[filled++] = v;
            }
        }
        // 打乱写出顺序，避免「已近似有序」干扰库排序观感
        for (int i = M - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int tmp = sample[i];
            sample[i] = sample[j];
            sample[j] = tmp;
        }
        try (DataOutputStream out = new DataOutputStream(
                new BufferedOutputStream(Files.newOutputStream(INPUT)))) {
            for (int v : sample) {
                out.writeInt(v);
            }
        }
        long ms = (System.nanoTime() - t0) / 1_000_000;
        System.out.printf("生成完成：%.1f MB，耗时 %d ms%n%n",
                Files.size(INPUT) / (1024.0 * 1024.0), ms);
    }

    static void runBenchmark() throws IOException {
        System.out.println("========== 排序对比 ==========");
        System.out.printf("n=%d, m=%d, 位图理论占用 ≈ %.2f MB (= n/8)%n%n",
                N, M, N / 8.0 / (1024 * 1024));

        // --- 1) 位图排序 ---
        long t0 = System.nanoTime();
        int[] bitmapSorted = bitmapSortFromFile(INPUT);
        long bitmapMs = (System.nanoTime() - t0) / 1_000_000;
        System.out.printf("[位图排序]     读文件+置位+扫位输出：%6d ms，输出 %d 个数%n",
                bitmapMs, bitmapSorted.length);

        // --- 2) 习题1思路：内存充足 → 读入数组 + 库排序 ---
        long t1 = System.nanoTime();
        int[] libSorted = librarySortFromFile(INPUT);
        long libMs = (System.nanoTime() - t1) / 1_000_000;
        System.out.printf("[库排序/习题1] 读文件+Arrays.sort：  %6d ms，输出 %d 个数%n",
                libMs, libSorted.length);

        // --- 3) 纯算法段对比（排除 I/O，看排序内核） ---
        int[] raw = readAll(INPUT);
        int[] forBitmap = Arrays.copyOf(raw, raw.length);
        int[] forLib = Arrays.copyOf(raw, raw.length);

        long t2 = System.nanoTime();
        int[] pureBitmap = bitmapSortInMemory(forBitmap);
        long pureBitmapMs = (System.nanoTime() - t2) / 1_000_000;

        long t3 = System.nanoTime();
        Arrays.sort(forLib);
        long pureLibMs = (System.nanoTime() - t3) / 1_000_000;

        System.out.println();
        System.out.println("---------- 纯内存内核（已读入，不含 I/O）----------");
        System.out.printf("[位图内核]     置位+扫位：  %6d ms%n", pureBitmapMs);
        System.out.printf("[Arrays.sort]  比较排序：  %6d ms%n", pureLibMs);

        // 正确性：两种结果必须一致
        boolean same = Arrays.equals(bitmapSorted, libSorted)
                && Arrays.equals(bitmapSorted, pureBitmap)
                && Arrays.equals(libSorted, forLib);
        System.out.println();
        System.out.println(same ? "校验：结果一致 ✓" : "校验：结果不一致 ✗");
        if (same && bitmapSorted.length > 0) {
            System.out.printf("样例：首=%d, 中=%d, 尾=%d%n",
                    bitmapSorted[0],
                    bitmapSorted[bitmapSorted.length / 2],
                    bitmapSorted[bitmapSorted.length - 1]);
        }
        System.out.println();
        System.out.println("观察提示：位图时间近似 O(n+m)，库排序 O(m log m)；");
        System.out.println("若 n 远大于 m，扫完整值域会拖慢位图；本参数 n=10m，通常位图仍有竞争力。");
    }

    /** 位图排序：long[] 作位向量，1 bit / 可能值。 */
    static int[] bitmapSortFromFile(Path path) throws IOException {
        long[] bits = new long[(N + 63) >>> 6]; // 每 long 64 bit
        int count = 0;
        try (DataInputStream in = new DataInputStream(
                new BufferedInputStream(Files.newInputStream(path)))) {
            for (int i = 0; i < M; i++) {
                int v = in.readInt();
                int idx = v >>> 6;
                long mask = 1L << (v & 63);
                if ((bits[idx] & mask) == 0) {
                    bits[idx] |= mask;
                    count++;
                }
            }
        }
        return emitFromBits(bits, count);
    }

    static int[] bitmapSortInMemory(int[] data) {
        long[] bits = new long[(N + 63) >>> 6];
        for (int v : data) {
            bits[v >>> 6] |= 1L << (v & 63);
        }
        return emitFromBits(bits, data.length);
    }

    static int[] emitFromBits(long[] bits, int count) {
        int[] out = new int[count];
        int p = 0;
        for (int i = 0; i < bits.length; i++) {
            long word = bits[i];
            while (word != 0) {
                int bit = Long.numberOfTrailingZeros(word);
                out[p++] = (i << 6) + bit;
                word &= word - 1; // 清最低置位
            }
        }
        return out;
    }

    static int[] librarySortFromFile(Path path) throws IOException {
        int[] data = readAll(path);
        Arrays.sort(data);
        return data;
    }

    static int[] readAll(Path path) throws IOException {
        int[] data = new int[M];
        try (DataInputStream in = new DataInputStream(
                new BufferedInputStream(Files.newInputStream(path)))) {
            for (int i = 0; i < M; i++) {
                data[i] = in.readInt();
            }
        }
        return data;
    }
}
