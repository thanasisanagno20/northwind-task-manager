# syntax=docker/dockerfile:1
# Frontend image: build the Angular app with Node, serve it with unprivileged nginx (also the /api reverse proxy).

FROM node:24.23.0-alpine AS build
WORKDIR /src
COPY package.json package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund
COPY . .
RUN npm run build

FROM nginxinc/nginx-unprivileged:1.30.6-alpine
COPY nginx/default.conf /etc/nginx/conf.d/default.conf
COPY --from=build /src/dist/frontend/browser/ /usr/share/nginx/html/
# nginx-unprivileged runs as uid 101 and listens on 8080; compose publishes it as localhost:4200.
EXPOSE 8080
