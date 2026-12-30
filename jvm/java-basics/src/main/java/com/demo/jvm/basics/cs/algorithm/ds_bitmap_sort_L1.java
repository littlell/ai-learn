/*
 * 编程珠玑 Ch1 习题3：位图排序（值域有界 + 元素互异 → 用 bit 标记代替比较）
 *
 * 编译：cd jvm/java-basics && mvn compile -q
 * 运行：java -cp target/classes com.demo.jvm.basics.cs.algorithm.ds_bitmap_sort_L1
 */
package com.demo.jvm.basics.cs.algorithm;

import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 直觉：把每个数当成下标「画勾」，再按勾的顺序念出来 → 自然有序。
 * 对比：Arrays.sort 是比较排序 O(m log m)；位图是 O(n+m)，内存约 n/8 字节。
 */
public class ds_bitmap_sort_L1 {

    static final int N = 10_000_000; // 值域 [0, N)
    static final int M = 1_000_000;  // 互异整数个数

    public static void main(String[] args) {
        int[] data = randomUnique(M, N); // 乱序输入

        // --- 位图排序 ---
        long t0 = System.nanoTime();
        int[] bitmapSorted = bitmapSort(data, N);
        long bitmapMs = (System.nanoTime() - t0) / 1_000_000;

        // --- 库排序（习题1：内存够就 Arrays.sort）---
        int[] lib = Arrays.copyOf(data, data.length);
        long t1 = System.nanoTime();
        Arrays.sort(lib);
        long libMs = (System.nanoTime() - t1) / 1_000_000;

        System.out.printf("n=%d m=%d 位图≈%.2fMB%n", N, M, N / 8.0 / (1024 * 1024));
        System.out.printf("位图排序: %d ms | Arrays.sort: %d ms | 一致? %s%n",
                bitmapMs, libMs, Arrays.equals(bitmapSorted, lib));
        System.out.printf("样例 首/中/尾: %d %d %d%n",
                bitmapSorted[0], bitmapSorted[M / 2], bitmapSorted[M - 1]);
    }

    /** 置位 → 按位序吐出有序数组。前提：data 中元素 ∈ [0,n) 且互异。 */
    static int[] bitmapSort(int[] data, int n) {
        // 每位对应一个可能值；long 存 64 bit，长度 ≈ n/64
        long[] bits = new long[(n + 63) / 64];

        // 置位：数 v → 第 (v/64) 个 long 的第 (v%64) 位
        for (int v : data) {
            bits[v / 64] |= 1L << (v % 64);
        }

        // 扫位：从低到高扫置位，还原成有序数列（无需比较）
        int[] out = new int[data.length];
        int p = 0;
        for (int wi = 0; wi < bits.length; wi++) {
            long word = bits[wi];
            while (word != 0) {
                int bit = Long.numberOfTrailingZeros(word); // 最低的 1 在哪
                out[p++] = wi * 64 + bit;                   // 还原数值
                word &= word - 1;                           // 清掉该 1，继续
            }
        }
        return out;
    }

    /** 从 [0, universe) 抽 count 个互异随机数（造实验数据，非本题重点）。 */
    static int[] randomUnique(int count, int universe) {
        boolean[] seen = new boolean[universe];
        int[] a = new int[count];
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (int i = 0; i < count; ) {
            int v = rnd.nextInt(universe);
            if (!seen[v]) {
                seen[v] = true;
                a[i++] = v;
            }
        }
        return a;
    }
}
