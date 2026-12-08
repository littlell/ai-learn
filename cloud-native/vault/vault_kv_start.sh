#!/usr/bin/env bash
# 工作包 A —— Vault 基础服务运维（独立）
# 职责：起 Vault、密钥入库、ACL、签发应用只读凭证。不编译、不跑任何业务 Java。
#
# 用法（仓库根目录）：
#   bash cloud-native/vault/vault_kv_start.sh
#   bash cloud-native/vault/vault_kv_start.sh cleanup

set -euo pipefail

CONTAINER="learn-vault-kv"
VAULT_ADDR="${VAULT_ADDR:-http://127.0.0.1:8200}"
ROOT_TOKEN="learn-root-token"
SECRET_PATH="secret/data/demo/payment"
POLICY_NAME="demo-payment-read"
IMAGE="hashicorp/vault:1.19"
TOKEN_FILE="/tmp/learn-vault-app-token.txt"
POLICY_FILE="/tmp/learn-vault-app-policy.hcl"

cleanup() {
  echo "==> [运维] 清理容器 $CONTAINER 与临时凭证文件"
  docker rm -f "$CONTAINER" >/dev/null 2>&1 || true
  rm -f "$POLICY_FILE" "$TOKEN_FILE"
  echo "完成"
}

if [[ "${1:-}" == "cleanup" ]]; then
  cleanup
  exit 0
fi

need() { command -v "$1" >/dev/null || { echo "缺少命令: $1"; exit 1; }; }
need docker
need curl
need jq

cleanup

echo "==> [运维] 启动 Vault dev（仅学习：内存存储、已知 root token、无 TLS）"
docker run -d --name "$CONTAINER" --cap-add=IPC_LOCK \
  -e VAULT_DEV_ROOT_TOKEN_ID="$ROOT_TOKEN" \
  -e VAULT_DEV_LISTEN_ADDRESS="0.0.0.0:8200" \
  -p 8200:8200 \
  "$IMAGE" >/dev/null

echo -n "==> [运维] 等待 Vault 就绪"
for i in $(seq 1 40); do
  if curl -sf "$VAULT_ADDR/v1/sys/health" >/dev/null 2>&1; then
    echo " OK"
    break
  fi
  echo -n "."
  sleep 0.5
  if [[ "$i" -eq 40 ]]; then
    echo " 超时"
    docker logs "$CONTAINER" || true
    exit 1
  fi
done

echo "==> [运维] 写入业务密钥（KV v2）path=$SECRET_PATH"
curl -sf -H "X-Vault-Token: $ROOT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"data":{"api_key":"pay_live_sk_demo_9f3a","owner":"payment-svc"}}' \
  "$VAULT_ADDR/v1/$SECRET_PATH" | jq '{version: .data.version, created_time: .data.created_time}'

echo "==> [运维] 创建最小权限 policy（应用仅 read）"
cat > "$POLICY_FILE" <<'EOF'
path "secret/data/demo/payment" {
  capabilities = ["read"]
}
EOF
jq -n --rawfile p "$POLICY_FILE" '{policy:$p}' \
  | curl -sf -H "X-Vault-Token: $ROOT_TOKEN" -H "Content-Type: application/json" \
      --data-binary @- "$VAULT_ADDR/v1/sys/policies/acl/$POLICY_NAME" >/dev/null
echo "    policy=$POLICY_NAME"

echo "==> [运维] 签发应用只读 token（TTL=10m）→ $TOKEN_FILE"
APP_TOKEN=$(curl -sf -H "X-Vault-Token: $ROOT_TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"policies\":[\"$POLICY_NAME\"],\"ttl\":\"10m\",\"display_name\":\"payment-svc\"}" \
  "$VAULT_ADDR/v1/auth/token/create" | jq -r '.auth.client_token')
echo "$APP_TOKEN" > "$TOKEN_FILE"
chmod 600 "$TOKEN_FILE"
echo "    app_token(前8)=${APP_TOKEN:0:8}…"

echo
echo "======== 运维交付给应用侧的契约（三要素）========"
echo "  VAULT_ADDR=$VAULT_ADDR"
echo "  VAULT_TOKEN=（已写入 $TOKEN_FILE，应用侧脚本会读取）"
echo "  VAULT_SECRET_PATH=$SECRET_PATH"
echo "  运维自检 root token（仅学习）: $ROOT_TOKEN"
echo "================================================"
echo
echo "本工作包到此结束（未启动任何 Java）。"
echo "可选验收：curl -s -H \"X-Vault-Token: $ROOT_TOKEN\" $VAULT_ADDR/v1/$SECRET_PATH | jq .data.data"
echo "应用侧另做：bash cloud-native/vault/vault_kv_run_java.sh"
echo "清理：bash cloud-native/vault/vault_kv_start.sh cleanup"
