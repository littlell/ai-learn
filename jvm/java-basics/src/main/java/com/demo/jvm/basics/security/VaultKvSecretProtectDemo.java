/*
 * Java 项目改造接入 Vault（工作包 B）：运行时只读拉取密钥
 *
 * 学习用默认值已写在代码里（正式项目禁止把 token 写进源码）：
 *   VAULT_ADDR=http://127.0.0.1:8200
 *   VAULT_TOKEN=learn-root-token
 *   VAULT_SECRET_PATH=secret/data/demo/payment
 * 仍可用环境变量覆盖；看只读 403 时：
 *   VAULT_TOKEN=$(cat /tmp/learn-vault-app-token.txt) java ...
 *
 * 前置（工作包 A）：bash cloud-native/vault/vault_kv_start.sh
 *
 * 运行（仓库根目录一条即可）：
 *   bash cloud-native/vault/vault_kv_run_java.sh
 * 或在 jvm/java-basics 下（务必带 compile，否则可能跑到旧 class）：
 *   mvn -q compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java -Dexec.mainClass=com.demo.jvm.basics.security.VaultKvSecretProtectDemo
 */

package com.demo.jvm.basics.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * 任意 Java 服务接入 Vault 的最小改造模型：启动时 GET 密钥。
 * 本 Demo 为方便练习默认使用 learn-root-token；生产应注入短时只读凭证，勿写进仓库。
 */
public class VaultKvSecretProtectDemo {

    /** 仅学习环境：与 vault_kv_start.sh 中 VAULT_DEV_ROOT_TOKEN_ID 一致。生产禁止硬编码。 */
    private static final String LEARN_DEFAULT_TOKEN = "learn-root-token";

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public static void main(String[] args) throws Exception {
        String addr = env("VAULT_ADDR", "http://127.0.0.1:8200");
        String token = env("VAULT_TOKEN", LEARN_DEFAULT_TOKEN);
        String path = env("VAULT_SECRET_PATH", "secret/data/demo/payment");

        System.out.println("=== Java 服务接入 Vault（只读拉取）===");
        System.out.println("VAULT_ADDR=" + addr);
        System.out.println("SECRET_PATH=" + path);
        System.out.println("TOKEN(前8位)=" + mask(token)
                + (LEARN_DEFAULT_TOKEN.equals(token) ? "  [学习默认 root，非生产写法]" : ""));
        System.out.println();

        // 1) 业务启动：拉取 api_key
        HttpResponse<String> read = vault(addr, token, "GET", path, null);
        System.out.println("[1] 读取密钥 → HTTP " + read.statusCode());
        if (read.statusCode() != 200) {
            System.err.println(read.body());
            System.err.println("提示：先跑 bash cloud-native/vault/vault_kv_start.sh");
            System.exit(2);
        }
        JsonNode data = MAPPER.readTree(read.body()).path("data").path("data");
        String apiKey = data.path("api_key").asText();
        int version = MAPPER.readTree(read.body()).path("data").path("metadata").path("version").asInt();
        System.out.println("    api_key(掩码)=" + mask(apiKey) + "  version=" + version);
        System.out.println("    → 项目改造点：启动时取密钥，不把 api_key 写进仓库");
        System.out.println();

        // 2) 写权限对照：root 能写；只读 app token 应 403
        String evilBody = "{\"data\":{\"api_key\":\"hacked-by-app\",\"owner\":\"payment-svc\"}}";
        HttpResponse<String> write = vault(addr, token, "POST", path, evilBody);
        System.out.println("[2] 尝试改写密钥 → HTTP " + write.statusCode());
        if (write.statusCode() == 200) {
            System.out.println("    → 当前凭证权限较高（如学习用 root），所以能写");
            System.out.println("    → 看 403：VAULT_TOKEN=$(cat /tmp/learn-vault-app-token.txt) 再运行本类");
        } else {
            System.out.println("    body=" + truncate(write.body(), 160));
            System.out.println("    → 只读凭证生效：业务服务不应持有写权限");
        }
        System.out.println();

        // 3) 对比明文配置
        System.out.println("[3] 对比：若写在 application.yml");
        System.out.println("    payment.api-key: " + apiKey);
        System.out.println("    → 会出现在 Git 历史、镜像层、备份、CI 日志中");
        System.out.println();
        System.out.println("结论：正式项目用环境变量/Agent/K8s 注入短时凭证；本 Demo 硬编码 token 仅方便本地练习。");
    }

    private static HttpResponse<String> vault(String addr, String token, String method, String path, String body)
            throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder()
                .uri(URI.create(addr + "/v1/" + path))
                .timeout(Duration.ofSeconds(10))
                .header("X-Vault-Token", token)
                .header("Content-Type", "application/json");
        if ("GET".equals(method)) {
            b.GET();
        } else {
            b.method(method, HttpRequest.BodyPublishers.ofString(body == null ? "" : body, StandardCharsets.UTF_8));
        }
        return HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static String env(String k, String def) {
        String v = System.getenv(k);
        return v == null || v.isBlank() ? def : v;
    }

    private static String mask(String s) {
        if (s == null || s.isEmpty()) return "(empty)";
        if (s.length() <= 8) return "****";
        return s.substring(0, 4) + "…****…";
    }

    private static String truncate(String s, int n) {
        if (s == null) return "";
        String one = s.replace('\n', ' ');
        return one.length() <= n ? one : one.substring(0, n) + "...";
    }
}
