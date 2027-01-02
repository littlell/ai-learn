/*
 * 编程珠玑 Ch1 习题6：每个整数最多出现 10 次时，如何改造位图排序？
 *
 * 思路：1 bit 只能表示「有/无」；要计数到 10，至少需要 ceil(log2(11))=4 bit/值。
 * 空间 ≈ n*4/8 = n/2 字节（n=1e7 → 约 5MB）。内存不够则像习题5一样分窗多趟。
 *
 * 编译：cd jvm/java-basics && mvn compile -q
 * 运行：java -cp target/classes com.demo.jvm.basics.cs.algorithm.ds_bitmap_count10_L1
 */
package com.demo.jvm.basics.cs.algorithm;

import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 本 demo 用 byte[] 作计数器（每值 1 字节，读起来直观）；
 * 书上紧凑方案是每值 4 bit 打包，空间约减半——公式见 main 打印。
 */
public class ds_bitmap_count10_L1 {

    static final int N = 1_000_000;   // 值域 [0,N)；缩小规模方便跑，道理与 1e7 相同
    static final int MAX_FREQ = 10;   // 每个整数最多出现次数
    static final int TOTAL = 500_000; // 生成这么多带重复的数

    public static void main(String[] args) {
        int[] data = randomWithMaxFreq(TOTAL, N, MAX_FREQ);

        // 理想紧凑位图：每值 4 bit → 字节数
        int packedBytes = (N * 4 + 7) / 8;
        System.out.printf("n=%d maxFreq=%d  4bit计数约需 %d KB；本demo用byte[]约 %d KB%n",
                N, MAX_FREQ, packedBytes / 1024, N / 1024);

        int[] sorted = countingBitmapSort(data, N, MAX_FREQ);
        int[] expect = Arrays.copyOf(data, data.length);
        Arrays.sort(expect);
        System.out.printf("一致? %s  输出长度=%d  样例尾=%d%n",
                Arrays.equals(sorted, expect), sorted.length, sorted[sorted.length - 1]);
        System.out.println("内存变少时：缩小每趟窗口（窗口宽度 ≈ 可用bit / 4），多趟扫输入，同习题5。");
    }

    /** 计数位图排序：cnt[v]++，再按 v=0..n-1 把 v 输出 cnt[v] 次。 */
    static int[] countingBitmapSort(int[] data, int n, int maxFreq) {
        byte[] cnt = new byte[n]; // 计数 0..maxFreq，byte 足够
        for (int v : data) {
            if (cnt[v] >= maxFreq) throw new IllegalArgumentException("超过最大次数: " + v);
            cnt[v]++; // 「置位」变成「加一」
        }
        int[] out = new int[data.length];
        int p = 0;
        for (int v = 0; v < n; v++) {
            for (int c = 0; c < cnt[v]; c++) out[p++] = v; // 按值序展开
        }
        return out;
    }

    /** 造数：反复随机抽 v，若尚未满 maxFreq 则收下。 */
    static int[] randomWithMaxFreq(int total, int n, int maxFreq) {
        byte[] cnt = new byte[n];
        int[] a = new int[total];
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (int i = 0; i < total; ) {
            int v = rnd.nextInt(n);
            if (cnt[v] < maxFreq) {
                cnt[v]++;
                a[i++] = v;
            }
        }
        return a;
    }
}
