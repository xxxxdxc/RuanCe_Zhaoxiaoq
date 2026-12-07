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

## 第一阶段：无后端页面预览

此预览用于页面交接，不需要启动后端。环境要求：Node.js `^22.18.0 || ^24.12.0`，pnpm `11.16.0`（与工作区 `packageManager` 一致）。

在克隆仓库后进入前端工作区；以下路径相对于 Git 仓库根目录：

```bash
cd deliverable/webconsole/src
pnpm install
pnpm dev
```

保持终端运行，然后在浏览器打开：

- 入口预览：[http://localhost:3001/dev/entrance](http://localhost:3001/dev/entrance)
- 仿真页面：[http://localhost:3001/dev/simulation](http://localhost:3001/dev/simulation)

从入口页左侧“电网仿真”或快捷按钮进入仿真页，选择 IEEE 9 节点（WSCC）并点击“运行仿真”，页面显示 Bus 5 的本地示例值 `336.54 kV`。停止服务按 `Ctrl+C`。首次启动需要处理依赖，后续开发保持服务运行即可。

注意：应直接访问上述预览地址。根路径 `/` 仍走正式平台的后端初始化检查，无后端时可能显示“无法获取初始化状态”。预览路由仅在开发环境注册，不提供真实登录、角色权限验证或仿真计算；错误提示区域是占位说明。生产构建不会注册这两个路由。

若未安装 pnpm，可在已有 Node.js/npm 的终端执行 `npm install -g pnpm@11.16.0` 后重新打开终端。安装依赖时不要提交本地安装产物或无关锁文件变化。后续真实菜单、角色权限和计算接口需与后端联调。
