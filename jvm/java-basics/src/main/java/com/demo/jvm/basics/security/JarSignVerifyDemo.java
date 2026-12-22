package com.demo.jvm.basics.security;

import java.io.IOException;
import java.io.InputStream;
import java.security.CodeSigner;
import java.security.cert.X509Certificate;
import java.util.Enumeration;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/*
 * 编译：javac -d jvm/java-basics/target/classes jvm/java-basics/src/main/java/com/demo/jvm/basics/security/JarSignVerifyDemo.java
 * 运行（从项目根目录执行）：
 *   java -cp jvm/java-basics/target/classes com.demo.jvm.basics.security.JarSignVerifyDemo <jar路径>
 *
 * 示例：
 *   # 1. 校验已签名的正常 JAR
 *   java -cp jvm/java-basics/target/classes com.demo.jvm.basics.security.JarSignVerifyDemo /tmp/jar-sign-demo/app-signed.jar
 *   # 2. 校验被篡改的 JAR（预期抛出 SecurityException）
 *   java -cp jvm/java-basics/target/classes com.demo.jvm.basics.security.JarSignVerifyDemo /tmp/jar-sign-demo/app-tampered.jar
 */
public class JarSignVerifyDemo {

    public static void main(String[] args) {
        if (args.length != 1) {
            System.err.println("用法: java -cp target/classes com.demo.jvm.basics.security.JarSignVerifyDemo <jar路径>");
            System.exit(1);
        }

        String jarPath = args[0];
        System.out.println("=== 开始校验 JAR: " + jarPath + " ===");

        // 第二个参数 verify = true：开启签名与摘要校验
        try (JarFile jarFile = new JarFile(jarPath, true)) {
            Enumeration<JarEntry> entries = jarFile.entries();
            int verifiedEntries = 0;

            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (entry.isDirectory() || entry.getName().startsWith("META-INF/")) {
                    continue;
                }

                // 关键点：必须完整读取 InputStream 至 EOF，JarFile 才会触发摘要比对并填充 CodeSigners
                drainStream(jarFile.getInputStream(entry));

                CodeSigner[] signers = entry.getCodeSigners();
                if (signers == null || signers.length == 0) {
                    System.out.println("[未签名] " + entry.getName());
                } else {
                    verifiedEntries++;
                    X509Certificate cert = (X509Certificate) signers[0].getSignerCertPath().getCertificates().get(0);
                    System.out.printf("[验签通过] %s | 签名者=%s | 算法=%s%n",
                            entry.getName(),
                            cert.getSubjectX500Principal().getName(),
                            cert.getSigAlgName());
                }
            }

            System.out.println("=== 校验结束：通过验签的条目数 = " + verifiedEntries + " ===");
        } catch (SecurityException e) {
            System.err.println("[验签失败 - 检测到篡改] " + e.getClass().getSimpleName() + ": " + e.getMessage());
            System.exit(2);
        } catch (IOException e) {
            System.err.println("[IO 异常] " + e.getMessage());
            System.exit(3);
        }
    }

    private static void drainStream(InputStream in) throws IOException {
        byte[] buffer = new byte[4096];
        try (InputStream stream = in) {
            while (stream.read(buffer) != -1) {
                // 读取完整字节流以触发 JarVerifier 摘要校验
            }
        }
    }
}
