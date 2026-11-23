#!/usr/bin/env bash
# 一键部署 C2 服务端到 Ubuntu 22.04 ECS
set -euo pipefail

APP_DIR="/opt/rat-c2"
PORT="${PORT:-8080}"

echo "[1/6] 更新源 + 安装基础工具"
export DEBIAN_FRONTEND=noninteractive
apt-get update -y -qq
apt-get install -y -qq curl ca-certificates git

echo "[2/6] 安装 Node.js 20"
if ! command -v node >/dev/null 2>&1 || [ "$(node -v | cut -d. -f1)" != "v20" ]; then
  curl -fsSL https://deb.nodesource.com/setup_20.x | bash - >/dev/null 2>&1
  apt-get install -y -qq nodejs
fi
echo "node: $(node -v), npm: $(npm -v)"

echo "[3/6] 部署代码到 $APP_DIR"
mkdir -p "$APP_DIR"
# 如果脚本和代码在同一目录，就复制；否则由主控端通过 tar 上传
if [ -f "$(dirname "$0")/index.js" ]; then
  cp -f "$(dirname "$0")/index.js" "$APP_DIR/"
  cp -f "$(dirname "$0")/panel.html" "$APP_DIR/"
  cp -f "$(dirname "$0")/package.json" "$APP_DIR/"
fi
cd "$APP_DIR"

echo "[4/6] 安装依赖"
npm install --production --silent

echo "[5/6] 安装 PM2 并启动"
npm install -g pm2 --silent
pm2 delete c2 >/dev/null 2>&1 || true
PORT="$PORT" pm2 start index.js --name c2 --max-memory-restart 300M --node-args="--max-old-space-size=256"
pm2 save

echo "[6/6] 配置防火墙"
if command -v ufw >/dev/null 2>&1; then
  ufw allow "$PORT/tcp" >/dev/null 2>&1 || true
fi

echo ""
echo "================ 部署完成 ================"
echo "面板地址: http://$(hostname -I | awk '{print $1}'):$PORT/panel"
echo "设备连接: ws://你的公网IP:$PORT"
echo "PM2 状态:"
pm2 list
echo ""
echo "⚠️ 别忘了去阿里云控制台安全组放行 TCP $PORT"
