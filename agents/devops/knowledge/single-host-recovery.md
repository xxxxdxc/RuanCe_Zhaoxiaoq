# 单机运行与恢复

[角色知识入口](README.md)

## 适用场景

DevOps 在隔离的单机 Docker 环境准备候选，或李佳雨独立复验指定构建。先核对任务范围、Git SHA、构建号和镜像摘要。容器演示入口使用固定项目名 `sconnect` 和固定的 282xx 端口。同一 Docker 引擎上复验前，先确认该项目和端口没有被别的测试使用。

## 可复用做法

1. 确认 Docker 引擎和 Compose 可用，核对磁盘空间、数据卷、端口和 Bash 工具链。按 [部署手册](../../../doc/deployment.md#accounts-and-credentials) 准备本机忽略的配置文件。凭据由获授权人员提供。
2. 在含指定构建的干净检出中从 Bash 运行以下命令。复验已交付构建前核对本地标签实际指向清单中的镜像摘要。缺镜像时按交付清单导入或获取指定版本，避免脚本重建后误用不同产物。

   ```bash
   docker info --format '{{.ServerVersion}}'
   docker compose version
   bash script/xcontainers.sh check
   bash script/xcontainers.sh render
   bash script/xinfra.sh --profile=containers up
   bash script/xcontainers.sh up
   bash script/xcontainers.sh status
   bash script/xcontainers.sh smoke
   ```

   仅在新建的演练数据卷上，按部署说明使用 `bash script/xcontainers.sh up --seed` 初始化。冒烟成功后按 QA 计划执行鉴权、算例及其他适用回归。
3. 采集证据时分别记录 `bash script/xinfra.sh --profile=containers status` 和 `bash script/xcontainers.sh status`。用 `bash script/xcontainers.sh logs` 查看应用日志，保留命令、时间、退出码、服务名和脱敏摘录。
4. 停机前暂停任务写入，登记构建、服务和数据版本，并按 [运维指南](../../../doc/operations.md) 备份 PostgreSQL、Cassandra 和本次用到的其他持久数据。保留可追溯的备份时间、备份范围、校验值及访问受控的存放位置。先运行 `bash script/xcontainers.sh down`，再运行 `bash script/xinfra.sh --profile=containers down`，保留卷。
5. 恢复时先确认上一可用构建的提交、镜像摘要和对应备份。将需要恢复的数据放入隔离实例验证，核对版本兼容性，再按启动流程执行健康检查、冒烟和 QA 要求的复查。记录故障、恢复耗时及实际结果，获得调度授权后恢复任务。

## 来源

[产品部署入口](../../../doc/deployment.md) · [执行主机记录](../runtime.md) · [部署记录模板](../../../templates/sprint/deployment.md)

## 验证

启动、回滚和换机复验待 Docker 引擎可用后执行。按 [部署记录](../../../templates/sprint/deployment.md) 登记对应提交、构建号、镜像或产物摘要、备份索引和实际结果。
