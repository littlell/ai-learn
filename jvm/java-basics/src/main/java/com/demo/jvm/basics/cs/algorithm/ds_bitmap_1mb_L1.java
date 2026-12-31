/*
 * 编程珠玑 Ch1 习题5：仅 1MB 内存时，如何做位图排序？
 *
 * 单趟需要 n bit ≈ 10_000_000/8 = 1.25MB，超界。
 * 解法：多趟——每趟只用 1MB 位图覆盖一段值域，扫完输入后输出该段有序结果。
 *
 * 编译：cd jvm/java-basics && mvn compile -q
 * 运行：java -cp target/classes com.demo.jvm.basics.cs.algorithm.ds_bitmap_1mb_L1
 */
package com.demo.jvm.basics.cs.algorithm;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 用「多次读输入 + 每趟一块位图」换空间。趟数 ≈ ceil(n / (8*1MB)) = 2，总时间约 O(趟数 × (m + 每趟位数))。
 */
public class ds_bitmap_1mb_L1 {

    static final int N = 10_000_000;
    static final int M = 1_000_000;
    static final int LIMIT_BYTES = 1024 * 1024;          // 严格 1MB 位图预算
    static final int BITS_PER_PASS = LIMIT_BYTES * 8;    // 每趟能覆盖的值域宽度 ≈ 8_388_608

    public static void main(String[] args) {
        int[] data = randomUnique(M, N);
        int passes = (N + BITS_PER_PASS - 1) / BITS_PER_PASS; // 向上取整：10M/8M → 2 趟

        long t0 = System.nanoTime();
        int[] sorted = multiPassBitmapSort(data, N);
        long ms = (System.nanoTime() - t0) / 1_000_000;

        int[] expect = Arrays.copyOf(data, data.length);
        Arrays.sort(expect);
        System.out.printf("位图预算=%dMB  每趟位数=%d  趟数=%d%n", LIMIT_BYTES / (1024 * 1024), BITS_PER_PASS, passes);
        System.out.printf("多趟位图: %d ms  一致? %s  样例尾=%d%n",
                ms, Arrays.equals(sorted, expect), sorted[M - 1]);
    }

    /** 多趟位图排序：第 t 趟只处理 [lo, hi) 内的数。 */
    static int[] multiPassBitmapSort(int[] data, int n) {
        int[] out = new int[data.length];
        int p = 0;
        long[] bits = new long[BITS_PER_PASS / 64]; // 固定 1MB，重复使用

        for (int lo = 0; lo < n; lo += BITS_PER_PASS) {
            int hi = Math.min(lo + BITS_PER_PASS, n);
            Arrays.fill(bits, 0L);

            // 扫全量输入：落在本趟窗口内的才置位（相对下标 v-lo）
            for (int v : data) {
                if (v >= lo && v < hi) {
                    int off = v - lo;
                    bits[off / 64] |= 1L << (off % 64);
                }
            }
            // 按位序吐出本窗口内的数（整体仍从小到大）
            for (int wi = 0; wi < bits.length; wi++) {
                long word = bits[wi];
                while (word != 0) {
                    int bit = Long.numberOfTrailingZeros(word);
                    int abs = lo + wi * 64 + bit;
                    if (abs < hi) out[p++] = abs; // 最后一趟窗口可能短于 BITS_PER_PASS
                    word &= word - 1;
                }
            }
        }
        return out;
    }

    /** 造数用（不算进「排序位图 1MB」预算）。 */
    static int[] randomUnique(int count, int universe) {
        Set<Integer> seen = new HashSet<>(count * 2);
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        while (seen.size() < count) seen.add(rnd.nextInt(universe));
        int[] a = new int[count];
        int i = 0;
        for (int v : seen) a[i++] = v;
        return a;
    }
}
