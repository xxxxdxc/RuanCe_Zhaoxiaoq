# webconsole

## Purpose

Vue 3 web console.

## Contents

- `src`: Vue 3 monorepo (`apps/console`, shared packages, pnpm workspace)
- `web`: Nginx configuration and static serving assets

## Toolchain

- Node.js `^22.18` or `^24.12`
- pnpm `>=11`

## Boundaries

- Talks to `core` over REST and WebSocket only.
- Contains no backend business logic.
- Keeps the GPL-3.0 license and copyright notices required by the Vue project.

## Development

```bash
cd src
pnpm install
pnpm run build:sconnect
```

Build output is written to `src/apps/console/dist` and served by `web/nginx.conf`.
