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
