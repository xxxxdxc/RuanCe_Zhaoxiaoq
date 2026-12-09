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

上述地址现为正式路由的兼容别名，需要后端启动、平台完成初始化并登录具备仿真权限的账号。开发与生产构建均注册，且均受守卫控制。

### 从工作台授予仿真权限

先登录租户管理员账号，点击平台左侧“仿真权限授权”，或访问 `/simulation/permissions`。未登录跳转登录页，非租户管理员访问被拒绝。

查询并选择本租户账号，点击“授予仿真权限”，核对邮箱后点击“确认授权”。
前端通过已有后端接口创建或复用租户级 GENERIC 角色“仿真工程师”，权限仅为
`{"SIMULATION":["WRITE"]}`；每个账号使用独立的“仿真授权-用户ID”用户组，
归属与目标账号相同，再通过 groupPermission 关联角色并将账号加入该组。
不修改目标账号原有角色，不授予 ALL 等额外权限，不修改数据库或后端实现。

如已有同名角色权限不同、专用组归属不符、有其他成员或其他授权，操作停止，
不会覆盖已有配置。部分请求成功后发生网络错误时可能留下角色或分组，
重新操作会复用合适的配置；不会自动删除资源。成功提示表示已读回并确认
成员关系和角色绑定，不表示已代替目标账号运行仿真；目标账号重新登录后
仍需实测 200/403。应保留未授权的对照账号，不要把所有客户账号都授权。

调用的接口：`GET /api/auth/user`、`GET /api/userInfos/all`、`GET /api/user/{userId}`、
`GET /api/roles`、`POST /api/role`、用户组查询/创建/成员查询接口、
`GET /api/userGroup/{userGroupId}/groupPermissions`、`POST /api/groupPermission`、
`POST /api/entityGroup/{entityGroupId}/addEntities` 和按用户查询所属组接口。
后端继续检查管理员实际的角色/用户组管理权限，前端可见性不能替代鉴权。

### 联调成功证据

页面显示结果、Network返回200及原始计算响应，并在后端日志找到对应用户、算例、节点和电压的本次计算记录后，才记录为真实联调通过。目前仅完成前端实现与离线检查，尚未连接真实接口。

当前API类型是交接契约的临时扩展，未手改生成的 `paths.ts` 或 `schema.d.ts`。后端可运行后应重新生成OpenAPI客户端并移除临时扩展。本分支尚无后端控制器，离线接口契约检查会报告 `/api/simulation/run` 未提供，待后端分支集成后核对，不能通过放宽检查掩盖。

若未安装 pnpm，可在已有 Node.js/npm 的终端执行 `npm install -g pnpm@11.16.0` 后重新打开终端。安装依赖时不要提交本地安装产物或无关锁文件变化。


### 正式仿真菜单与访问权限

登录后，具有有效 GENERIC `SIMULATION:WRITE`（包括服务端支持的 ALL 通配权限）的租户/客户账号，会在平台的“仿真工作台”下拉菜单中看到“电网仿真”，角色区域显示“仿真工程师”。这是有效权限对应的前端身份标识，不修改账号的基础角色。SYS_ADMIN 不自动获得仿真权限。

“仿真工作台”仅作为父菜单，包含“电网仿真”（`/simulation/run`）和“仿真权限授权”（`/simulation/permissions`）两个页面，按各自权限显示。旧工作台地址 `/simulation/workspace` 已兼容到电网仿真页面，不再展示单独的工作台。旧地址 `/dev/entrance`、`/dev/simulation` 是同一路由的兼容别名，均执行初始化、登录和权限守卫；不再匿名放行。无权限直接访问进入 403 页面。授权管理独立在 `/simulation/permissions`，仅租户管理员可用。权限授予或撤销后，重新登录刷新菜单与身份；服务端始终逐次校验计算请求。

这些路由不再依赖 DEV 开关，开发和生产构建均注册。部署时需配置 SPA history 回退，并将 API 指向运行中的后端。仅完成前端构建不代表部署成功或联调验收通过。

仿真权限查询为可降级步骤：最多等待 5 秒；超时、网络或服务端错误时保留普通登录与基础角色，隐藏电网仿真入口及仿真工程师身份，直接访问仍被拒绝。401 认证失效和 423 初始化要求继续交由原登录流程处理。系统管理员不查询仿真权限。权限恢复后重新登录以刷新。
