/*
 * 编程珠玑 Ch1 习题4：生成 [0,n) 内 k 个互异、且顺序随机的整数
 *
 * 编译：cd jvm/java-basics && mvn compile -q
 * 运行：java -cp target/classes com.demo.jvm.basics.cs.algorithm.ds_random_k_L1
 */
package com.demo.jvm.basics.cs.algorithm;

import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 核心问题：用前 k 个正整数造数据，几乎不改位图耗时，却会让 Arrays.sort「假快」。
 * 做法：部分 Fisher–Yates——只洗牌前 k 个位置，得到均匀随机的 k 元子集 + 随机顺序。
 */
public class ds_random_k_L1 {

    static final int N = 10_000_000; // 值域 [0, N)
    static final int K = 1_000_000;  // 要抽的个数

    public static void main(String[] args) {
        // --- 坏数据：0..K-1 已有序，会歪曲「系统排序」耗时 ---
        int[] sequential = new int[K];
        for (int i = 0; i < K; i++) sequential[i] = i;

        // --- 好数据：互异 + 随机顺序（本题答案）---
        int[] randomOrder = partialFisherYates(K, N);

        System.out.printf("n=%d k=%d%n", N, K);
        System.out.printf("前k正整数 + sort: %d ms  （输入已有序，耗时被低估）%n", sortMillis(sequential));
        System.out.printf("部分Fisher-Yates + sort: %d ms  （更接近真实乱序）%n", sortMillis(randomOrder));
        System.out.printf("随机样本前5: %s%n", Arrays.toString(Arrays.copyOf(randomOrder, 5)));
    }

    /**
     * 部分 Fisher–Yates：在 0..n-1 上只做 k 次交换，取前 k 个。
     * 每次把 a[i] 与 a[i..n-1] 中随机位置交换 → 前 k 个是均匀随机子集且顺序随机。
     */
    static int[] partialFisherYates(int k, int n) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = i; // 牌堆：0,1,2,...,n-1

        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (int i = 0; i < k; i++) {
            // 只从「还没固定」的后缀 [i, n) 里抽一张，换到位置 i
            int j = i + rnd.nextInt(n - i);
            int tmp = a[i];
            a[i] = a[j];
            a[j] = tmp;
        }
        return Arrays.copyOf(a, k); // 前 k 张即所求
    }

    static long sortMillis(int[] src) {
        int[] copy = Arrays.copyOf(src, src.length);
        long t0 = System.nanoTime();
        Arrays.sort(copy);
        return (System.nanoTime() - t0) / 1_000_000;
    }
}
