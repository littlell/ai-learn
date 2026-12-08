#!/usr/bin/env bash
# 工作包 B —— Java 项目改造接入（独立）
# 职责：只消费运维交付的三要素，编译并启动已接入 Vault 的 Java Demo。
# 不起容器、不写 policy、不发 token。
#
# 前置：已完成 bash cloud-native/vault/vault_kv_start.sh
# 用法（仓库根目录）：bash cloud-native/vault/vault_kv_run_java.sh

set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
VAULT_ADDR="${VAULT_ADDR:-http://127.0.0.1:8200}"
SECRET_PATH="${VAULT_SECRET_PATH:-secret/data/demo/payment}"
TOKEN_FILE="/tmp/learn-vault-app-token.txt"
ROOT_TOKEN="learn-root-token"

need() { command -v "$1" >/dev/null || { echo "缺少命令: $1"; exit 1; }; }
need curl
need jq
need mvn
need java

echo "==> [应用] 检查运维交付是否就绪"
if ! curl -sf "$VAULT_ADDR/v1/sys/health" >/dev/null 2>&1; then
  echo "Vault 未就绪（$VAULT_ADDR）。请先完成运维工作包："
  echo "  bash cloud-native/vault/vault_kv_start.sh"
  exit 1
fi
if [[ ! -f "$TOKEN_FILE" ]]; then
  echo "缺少应用凭证文件 $TOKEN_FILE。请先完成运维工作包（签发只读 token）。"
  exit 1
fi
APP_TOKEN="$(tr -d '[:space:]' < "$TOKEN_FILE")"
if [[ -z "$APP_TOKEN" ]]; then
  echo "凭证文件为空：$TOKEN_FILE"
  exit 1
fi

echo
echo "======== Java 服务接入清单（任意业务服务同构）========"
echo "  1. VAULT_ADDR         = $VAULT_ADDR"
echo "  2. VAULT_TOKEN         = 只读短时凭证（来自运维，$TOKEN_FILE）"
echo "  3. VAULT_SECRET_PATH   = $SECRET_PATH"
echo "  4. 启动时 GET 拉取密钥；无写权限（预期写操作 403）"
echo "  5. 密钥不进仓库 / 不写死 application.yml"
echo "======================================================"
echo

echo "==> [应用] 启动 VaultKvSecretProtectDemo"
cd "$ROOT/jvm/java-basics"
export VAULT_ADDR
export VAULT_SECRET_PATH="$SECRET_PATH"
# 不强制 export VAULT_TOKEN → Java 用代码内学习默认 learn-root-token
# 看只读 403：VAULT_TOKEN=$APP_TOKEN bash cloud-native/vault/vault_kv_run_java.sh
mvn -q compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java \
  -Dexec.mainClass=com.demo.jvm.basics.security.VaultKvSecretProtectDemo

echo
echo "==> [观察] 运维轮换密钥后，应用仍只读最新版（协作结果，非应用改 Vault）"
curl -sf -H "X-Vault-Token: $ROOT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"data":{"api_key":"pay_live_sk_rotated_1a2b","owner":"payment-svc"}}' \
  "$VAULT_ADDR/v1/$SECRET_PATH" | jq '{version: .data.version}'
curl -sf -H "X-Vault-Token: $APP_TOKEN" "$VAULT_ADDR/v1/$SECRET_PATH" \
  | jq '{version: .data.metadata.version, api_key_prefix: (.data.data.api_key[0:12]+"…")}'

echo
echo "请你核对：上面 Demo 是否出现 [1] HTTP 200 与 [2] HTTP 403。"
echo "学完收尾时告诉我，由我执行：bash cloud-native/vault/vault_kv_start.sh cleanup"
