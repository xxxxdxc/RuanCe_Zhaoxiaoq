# SConnect — web console image.
#
# The Vben build (pnpm) stays on the host: the image only serves the produced
# `dist`, which keeps the build offline-friendly and the image small.
#
#   pnpm --prefix deliverable/webconsole/src run build:sconnect
#   docker build -f script/deploy/image/webconsole.Dockerfile -t sconnect/webconsole:local .
#
# Build context is the repository root.

ARG NGINX_IMAGE=nginx:1.27-alpine
FROM ${NGINX_IMAGE}

# The image entrypoint runs envsubst over every *.template in this directory and
# writes the result to /etc/nginx/conf.d/, so CORE_HTTP_PORT can change without
# rebuilding the image.
COPY script/deploy/image/webconsole.conf.template /etc/nginx/templates/default.conf.template
COPY deliverable/webconsole/src/apps/console/dist /usr/share/nginx/html

ENV CORE_HTTP_HOST=core \
    CORE_HTTP_PORT=28080

EXPOSE 80
