# 环境史（environment-history）

来源：审计 04 报告（A/B/C 三链表）、各 run 记录、SM 实测（2026-12-28）。时间均为 2026-12（北京时间）。

## 一、三条链路对比（S1 末期事实，AUD-01/02/17 根基）

| 维度 | A 链（QA 验证用） | B 链（DevOps 构建/部署） | C 链（人工验收指定） |
|---|---|---|---|
| 前端 | Vite dev 3001（源 feat/s1-008 树；S1-016 后停止） | 容器 webconsole 28200（冒烟后 app 层 down） | 指定 28200 |
| 后端 | 宿主机 core 28180（f903e4a，S1-015-B2 源） | 容器 core 28280（demo 栈，非同一实例） | 28200 UI + 28180 API 混用 |
| 内核 | 宿主机 .venv-sim（pandapower 3.5.6/Python 3.13.7）真实计算 | JRE 镜像无 Python（D5 已登记）——不可仿真 | C 链不可真实仿真 |
| 结论 | QA 全绿在此链 | 仅健康/静态冒烟 | 无系统级已验证入口 |

组长 2026-12-28 裁决：统一采用宿主机链（3001→28180→Python 内核+compose infra），28200 混合验收暂停（整改 S1R-01 承接，现随整改一并暂停）。

## 二、关键环境事件时间线
| 时间 | 事件 | 处置 | 记录 |
|---|---|---|---|
| 12-24 20:42 | S1-004 run1：script/xaccount 缺失阻塞 | 只读排查→定性自选占位→组长授权 | kanban run 1/2 |
| 12-25 ~01:15 | S1-004 run7：供应商连接错误 exit 75 | SM reclaim 重派 run8 | kanban runs |
| 12-25 22:0x | S1-016 run9 期间 C 盘 100%（Errno 28）QA worker 挂死 | 清 npm/pip 缓存（C: 2.3G→7.6G）、npm 缓存迁 D:、reclaim 重派 | kanban + SM comment |
| 12-26 00:xx | S1-015 期间 Docker 引擎宕（C 盘 0 字节，8 进程挂死） | devops 官方阶梯失败→**组长人工退出 Docker Desktop**→SM unblock 重派 | S1-015/run-1.md「Docker 引擎事故」 |
| 12-26 13:3x-14:0x | S1-015 第二次引擎事故（WSL VM 内存）+ edge.env 会话污染（Kafka bootstrap 不可解析） | 官方命令恢复；启动命令显式 env -u 容器风格键 | 同上 |
| 12-26 | Docker disk-image 迁移至 E 盘（组长操作） | C 盘压力缓解 | SM 会话记录 |
| 12-28 实测 | 28180/28195 Up；3001/28200 停止；dev kafka-1 Exited(137) 32h；demo app 无容器 | 归档留证，未处置（整改暂停） | agent-runtime.md |

## 三、构建与运行版本绑定
| 构建/服务 | 源 SHA | 镜像/产物 | 状态 |
|---|---|---|---|
| S1-015-B2（候选） | f903e4a1e33f… | app 47a453d46fda / webconsole dbc5d7ff9765 / 25 boot jar + dist | 历史候选（缺 S1-013/017/r2，AUD-03） |
| 28180 dev core | f903e4a（宿主机进程 + .venv-sim） | — | 运行中 |
| 28195 core | S1-017 开发分支构建 | — | 运行中（非候选，组长已批单链后应停，随整改暂停一并挂起） |
| demo 栈 | 旧镜像 | infra 7 容器 Up、app 无 | 28200 链退役待整改恢复 |
| dev infra | — | 7 容器 Up（kafka-1 Exited 137） | kafka 恢复待定 |

## 四、留守/撤销协议状态
S1R-01 定义了留守（验收窗口 30 分钟健康检查）与撤销协议，随整改暂停未执行。当前无可验收状态（28200 无监听、3001 停止），符合「环境关闭后撤销可验收状态」要求；恢复步骤在 S1-015/run-1.md 与 S1R-01 卡。
