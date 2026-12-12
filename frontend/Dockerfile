# syntax=docker/dockerfile:1
# (First line: selects the Dockerfile syntax version, which enables features such as --mount below.)
# Frontend image: build the Angular app with Node, serve it with unprivileged nginx (also the /api reverse proxy).
# Two stages: Node (heavy, build only) and nginx (small, runs the site).

# ---- Stage 1: build the Angular app ----
# Node 24 on Alpine Linux; "AS build" names the stage.
FROM node:24.23.0-alpine AS build
WORKDIR /src
# Copy only the dependency lists first, so the (slow) npm install is cached until they change.
COPY package.json package-lock.json ./
# npm ci installs exactly what package-lock.json says (reproducible). The cache mount speeds up rebuilds.
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund
# Now copy the rest of the source code (see .dockerignore for what is left out).
COPY . .
# Production build into dist/frontend/browser.
RUN npm run build

# ---- Stage 2: serve with nginx ----
# nginx that runs as a normal user (uid 101) instead of root.
FROM nginxinc/nginx-unprivileged:1.31.7-alpine
# Our nginx configuration: security headers, SPA fallback, /api proxy, rate limit.
COPY nginx/default.conf /etc/nginx/conf.d/default.conf
# Only the built files are copied from the first stage; Node and the source code stay behind.
COPY --from=build /src/dist/frontend/browser/ /usr/share/nginx/html/
# nginx-unprivileged runs as uid 101 and listens on 8080; compose publishes it as localhost:4200.
EXPOSE 8080
