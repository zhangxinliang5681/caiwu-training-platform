#!/usr/bin/env bash
# 从运行中的后端导出 OpenAPI 契约到 docs/openapi.yaml（springdoc 提供）。
# 用法：先启动后端（需连上 MySQL），再运行本脚本。可传自定义地址。
#   bash scripts/gen-openapi.sh [http://localhost:8080/v3/api-docs.yaml]
set -euo pipefail
URL="${1:-http://localhost:8080/v3/api-docs.yaml}"
OUT="$(cd "$(dirname "$0")/.." && pwd)/docs/openapi.yaml"
curl -fsS "$URL" -o "$OUT"
echo "OpenAPI 已导出到 $OUT"
echo "提示：随后可在 packages/api-client 用 openapi-typescript 生成前端 SDK。"
