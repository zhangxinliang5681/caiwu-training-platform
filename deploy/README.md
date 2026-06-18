# 部署上线（S9e）

一键拉起整套：**mysql + redis + api(Spring Boot) + web(nginx)**。

## 快速开始

```bash
cp deploy/.env.example deploy/.env      # 按生产填写密钥（红线：改掉所有 dev 默认值）
docker compose -f deploy/docker-compose.yml --env-file deploy/.env up -d --build
# 浏览器打开 http://localhost:8088 （或 .env 里 WEB_PORT 配的端口）
```

种子账号（首启幂等创建）：`admin` / `teacher` / `student`，口令 = `FINLAB_DEMO_PASSWORD`（默认 `finlab123`）。

## 拓扑与端口

```
浏览器 ──> web(nginx, 主机 ${WEB_PORT:-8088} → 容器 80) ──/api 反代──> api(容器 8080) ──> mysql(容器 3306)
                                                                          └──> redis(占位，二期限流用)
```

- **仅 web 暴露主机端口**；mysql/redis/api 只走 compose 内网。
- 刻意不映射 api:8080 / mysql:3306 到主机——本机 **8080 在 Windows 保留段、3306 被本地 MySQL 占用**（见 project-memory 常见坑 2）。需直连 api 调试时，在 docker-compose.yml 取消 `ports: ["8888:8080"]` 注释。

## 配置要点

- **profile**：api 以 `SPRING_PROFILES_ACTIVE=prod` 启动 → 读 `application-prod.yml`（数据源连容器内 `mysql` 服务、Flyway 自动迁 V1..V30、考核超时硬截止默认开）。
- **密钥全走环境变量**（`.env`）：`MYSQL_ROOT_PASSWORD` / `FINLAB_JWT_SECRET` / `FINLAB_DEMO_PASSWORD` / `FINLAB_ASSISTANT_CRYPTO_KEY`。助教模型 provider/key 不在此配——启动后管理端「模型配置」界面维护、密文落库（ADR-016）。
- **启动顺序**：api `depends_on` mysql 的 `service_healthy`（mysql healthcheck 就绪后才启 api，避免首启连不上库）。
- **数据持久化**：mysql 数据在具名卷 `mysql-data`；`docker compose down` 不删数据，`down -v` 才清。

## 常用命令

```bash
docker compose -f deploy/docker-compose.yml --env-file deploy/.env logs -f api   # 看后端日志
docker compose -f deploy/docker-compose.yml --env-file deploy/.env ps            # 看状态
docker compose -f deploy/docker-compose.yml --env-file deploy/.env down          # 停（留数据）
docker compose -f deploy/docker-compose.yml --env-file deploy/.env config        # 校验/展开最终配置
```

## 构建注意

- 前端镜像用 npmmirror 源 + 放宽超时（官方源 esbuild 等易超时，见常见坑 6）。
- 后端镜像在 `maven:3.9-eclipse-temurin-17` 内 `mvn -DskipTests package` 打 fat jar，再拷进 JRE 运行镜像（多阶段）。首次构建需联网拉 Maven/npm 依赖，耗时较长。
- 根 `.dockerignore` 已排除 node_modules/target/dist/.git 等，避免 COPY 巨大上下文。

## 压测

容量/吞吐压测见 [loadtest/README.md](loadtest/README.md)（k6 打活实例 + 后端并发正确性 IT）。
