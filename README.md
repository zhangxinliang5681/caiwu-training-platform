# 财务综合实训平台（finlab）

对标网中网/用友/金蝶 · 面向职校财会专业 · 真实多人教学 · 全科目综合实训。

## 技术栈
- 前端：Vue 3 + Vite + TS（`apps/web`，portal=端 / module=域 双轴）
- 后端：Spring Boot 3 + MyBatis-Plus（Java 17，`apps/api`，Maven 多模块）
- 数据：MySQL 8 + Redis ｜ 迁移 Flyway ｜ 测试 JUnit5 + ArchUnit

## 目录
```
apps/api      后端（Maven 多模块：common/accounting-api+core/iam/grading/tax/training/teaching/bootstrap）
apps/web      前端（src/{app,portals,modules,shared,stores,api,mocks}）
packages/api-client  openapi 生成的 TS SDK（勿手改）
docs          ubiquitous-language.md / module-map.md / design / PRD / openapi.yaml
deploy        docker-compose + Dockerfile + nginx
scripts       verify.sh 等
_reference    旧 demo 归档（不入库）
```

## 快速开始
```bash
# 后端：编译 + 架构边界测试
mvn -f apps/api/pom.xml -B test

# 前端：安装依赖（首次）
corepack enable && pnpm install
pnpm --filter @finlab/web dev

# 仓库自检
bash scripts/verify.sh
```

## 开发约定
见 `CLAUDE.md`（垂直切片开发法）、`docs/module-map.md`（模块边界，ArchUnit 强制）、`docs/ubiquitous-language.md`（命名权威）。
