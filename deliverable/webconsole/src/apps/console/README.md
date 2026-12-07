# SConnect web application

This directory contains the Vben Admin v5 frontend for SConnect.

- [English setup and deployment guide](../../README.md)
- [中文安装与部署说明](../../README.zh-CN.md)

Run the workspace commands from the repository root:

```bash
pnpm install
pnpm dev
pnpm check:sconnect
pnpm build
```

Configure the development backend in `apps/console/.env.development.local` with `VITE_XY_TARGET=http://localhost:8080`. The development server uses port `3001`; the production output is `apps/console/dist`.

当前目录为 SConnect 主应用。完整功能范围、版本说明、默认账号、环境配置和部署示例请以根目录中英文 README 为准。

## 第一阶段：仿真接口接入页

页面仍可在无后端时打开，但运行仿真需要真实登录和提供仿真接口的后端。环境要求：Node.js `^22.18.0 || ^24.12.0`，pnpm `11.16.0`（与工作区 `packageManager` 一致）。

在克隆仓库后进入前端工作区；以下路径相对于 Git 仓库根目录：

```bash
cd deliverable/webconsole/src
pnpm install
pnpm dev
```

保持终端运行，然后在浏览器打开：

- 入口预览：[http://localhost:3001/dev/entrance](http://localhost:3001/dev/entrance)
- 仿真页面：[http://localhost:3001/dev/simulation](http://localhost:3001/dev/simulation)

停止服务按 `Ctrl+C`。首次启动需要处理依赖，后续开发保持服务运行即可。

### 联调前配置

在 `apps/console/.env.development.local` 中填写后端地址（文件不提交）：

```dotenv
VITE_XY_TARGET=http://localhost:28180
```

修改后重启 `pnpm dev`。Windows PowerShell 也可临时设置：

```powershell
$env:VITE_XY_TARGET='http://localhost:28180'
pnpm dev
```

1. 后端需包含 `feat/simulation-backend` 的接口及Python内核，主分支当前没有仿真接口。后端启动步骤以组员3确认的可用版本为准。
2. 先通过 `/auth/login` 登录已有账号，再打开 `/dev/simulation`；未登录时可点击页面的“登录平台”链接，登录后应返回仿真页。账号必须具备 `SIMULATION:WRITE`，不假定某个默认账号已有权限。
3. 选择算例并点击运行。页面提交 `{ "case_id": "ieee9_wscc" }` 到 `POST /api/simulation/run`，复用现有登录态和 `X-Authorization`，没有自行读取或保存令牌。
4. 成功后展示后端返回的节点、电压与单位，显示电压保留两位小数，另保留原始返回精度供测试核对。页面没有固定电压兜底。
5. 403显示权限不足；不收敛显示后端原因；网络、HTTP错误或结果格式异常均不保留旧结果。运行中禁止重复提交；账号改变或离开页面时取消前端等待（不保证后端计算停止）。

浏览器Network通常仍显示 `localhost:3001/api/simulation/run`，由Vite代理转发到28180；不能据浏览器URL端口判断代理是否生效。仿真请求单独使用250秒超时，覆盖内核预热和计算等待，其他接口保持原设置。

无后端时直接打开上述开发路由可以查看布局；根路径 `/` 仍检查正式平台初始化，可能提示“无法获取初始化状态”。这两个开发路由不限制页面访问，但计算接口由后端鉴权；正式菜单、角色展示与页面权限仍待集成。生产构建不会注册这两个路由。

### 联调成功证据

页面显示结果、Network返回200及原始计算响应，并在后端日志找到对应用户、算例、节点和电压的本次计算记录后，才记录为真实联调通过。目前仅完成前端实现与离线检查，尚未连接真实接口。

当前API类型是交接契约的临时扩展，未手改生成的 `paths.ts` 或 `schema.d.ts`。后端可运行后应重新生成OpenAPI客户端并移除临时扩展。本分支尚无后端控制器，离线接口契约检查会报告 `/api/simulation/run` 未提供，待后端分支集成后核对，不能通过放宽检查掩盖。

若未安装 pnpm，可在已有 Node.js/npm 的终端执行 `npm install -g pnpm@11.16.0` 后重新打开终端。安装依赖时不要提交本地安装产物或无关锁文件变化。
