#!/usr/bin/env bash
# 已拆成两个独立工作包（勿再一键串跑，以免混掉「运维 vs 应用接入」边界）：
#
#   工作包 A（Vault 运维）：
#     bash cloud-native/vault/vault_kv_start.sh
#     bash cloud-native/vault/vault_kv_start.sh cleanup
#
#   工作包 B（Java 项目接入）：
#     bash cloud-native/vault/vault_kv_run_java.sh
#
# 你只需各触发一条命令；内部细节已脚本化。

set -euo pipefail

cat <<'EOF'
本脚本不再一键串跑。请分别执行两个独立工作包：

  # 1) 运维：起 Vault + 交付三要素（ADDR / TOKEN / PATH）
  bash cloud-native/vault/vault_kv_start.sh

  # 2) 可选验收：看密钥是否在 Vault
  curl -s -H "X-Vault-Token: learn-root-token" \
    http://127.0.0.1:8200/v1/secret/data/demo/payment | jq .data.data

  # 3) 应用：像启动业务 Java 一样只消费三要素
  bash cloud-native/vault/vault_kv_run_java.sh

清理（运维工作包）：
  bash cloud-native/vault/vault_kv_start.sh cleanup
EOF
exit 1
