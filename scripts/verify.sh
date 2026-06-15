#!/usr/bin/env bash
# 仓库自检：结构 + 后端构建/边界测试（+ 前端类型检查，若已装依赖）。退出码 0 = OK。
set -uo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
fail=0

echo "== 1. 关键结构检查 =="
for p in CLAUDE.md docs/ubiquitous-language.md docs/module-map.md \
         apps/api/pom.xml apps/web/package.json packages/api-client/package.json \
         deploy/docker-compose.yml; do
  if [ -e "$p" ]; then echo "  ✓ $p"; else echo "  ✗ 缺失 $p"; fail=1; fi
done

echo "== 2. 后端：编译 + ArchUnit 边界测试 =="
if command -v mvn >/dev/null 2>&1; then
  if mvn -f apps/api/pom.xml -B -q test; then echo "  ✓ 后端 BUILD + 边界测试通过"; else echo "  ✗ 后端构建/测试失败"; fail=1; fi
else
  echo "  ! 未装 maven，跳过"
fi

echo "== 3. 前端：类型检查（仅当已 install）=="
if [ -d apps/web/node_modules ]; then
  if (cd apps/web && npm run -s typecheck); then echo "  ✓ 前端类型检查通过"; else echo "  ✗ 前端类型检查失败"; fail=1; fi
else
  echo "  ! 前端未 install（corepack enable && pnpm install），跳过"
fi

echo "================"
[ "$fail" -eq 0 ] && echo "verify: OK (exit 0)" || echo "verify: FAILED (exit 1)"
exit $fail
