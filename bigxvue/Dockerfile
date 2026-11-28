# bigxvue 前端镜像：Node 构建 → Nginx 运行
# 用法示例：
#   docker build -t bigx/web:latest ./bigxvue
# 构建时可注入网关地址（对应 .env.production 的 VITE_GATEWAY_URL）：
#   docker build --build-arg VITE_GATEWAY_URL=https://gateway.example.com -t bigx/web:latest ./bigxvue

# ---------- 构建阶段 ----------
FROM node:20-alpine AS build
WORKDIR /build

COPY package.json package-lock.json ./
RUN npm ci

ARG VITE_GATEWAY_URL=https://localhost:8443
ENV VITE_GATEWAY_URL=${VITE_GATEWAY_URL}

COPY . .
RUN npm run build

# ---------- 运行阶段 ----------
FROM nginx:1.27-alpine
COPY --from=build /build/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf

EXPOSE 80
