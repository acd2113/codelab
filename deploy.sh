#!/usr/bin/env bash
set -euo pipefail

# ============================================
# CodeLab OJ — 一键本地部署脚本
# ============================================
# 用法:
#   ./deploy.sh           前后端分开启动（开发模式）
#   ./deploy.sh --docker  Docker Compose 一键部署（生产模式）
# ============================================

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
CYAN='\033[0;36m'
NC='\033[0m'

log()  { echo -e "${GREEN}[✓]${NC} $*"; }
warn() { echo -e "${YELLOW}[!]${NC} $*"; }
err()  { echo -e "${RED}[✗]${NC} $*"; exit 1; }
info() { echo -e "${CYAN}[>]${NC} $*"; }

DOCKER_MODE=false
if [ "${1:-}" = "--docker" ]; then
    DOCKER_MODE=true
fi

echo ""
echo "  ╔═══════════════════════════════════╗"
echo "  ║     CodeLab OJ 一键部署脚本       ║"
if $DOCKER_MODE; then
echo "  ║     模式: Docker Compose           ║"
else
echo "  ║     模式: 前后端分离开发           ║"
fi
echo "  ╚═══════════════════════════════════╝"
echo ""

# ---- 1. 检查依赖 ----
info "检查环境依赖..."

command -v docker  >/dev/null 2>&1 || err "Docker 未安装，请先安装 Docker Desktop"

if ! $DOCKER_MODE; then
    command -v java    >/dev/null 2>&1 || err "Java 未安装，需要 JDK 17+"
    command -v mvn     >/dev/null 2>&1 || err "Maven 未安装，需要 Maven 3.9+"
    command -v node    >/dev/null 2>&1 || err "Node.js 未安装，需要 Node.js 20+"
    log "依赖检查通过 (docker / java / maven / node)"
else
    log "依赖检查通过 (docker)"
fi

# ---- 2. 环境变量 ----
info "检查环境配置..."

if [ ! -f .env ]; then
    cp .env.example .env
    warn ".env 已从 .env.example 创建，请编辑 .env 填入密码等信息后重新运行"
    exit 0
fi

log ".env 配置文件已就绪"

# ============================================
# Docker Compose 模式
# ============================================
if $DOCKER_MODE; then
    info "Docker Compose 构建并启动所有服务..."

    docker compose up -d --build

    log "所有服务已启动"
    echo ""
    echo "  ╔═══════════════════════════════════╗"
    echo "  ║       部署完成！                  ║"
    echo "  ╠═══════════════════════════════════╣"
    echo "  ║  前端:  http://localhost          ║"
    echo "  ║  后端:  http://localhost:8080     ║"
    echo "  ║  管理:  /system                   ║"
    echo "  ║  账号:  admin / 123456            ║"
    echo "  ╚═══════════════════════════════════╝"
    echo ""
    exit 0
fi

# ============================================
# 前后端分离模式
# ============================================

# ---- 3. 启动基础设施 ----
info "启动 Docker 基础设施 (MySQL + Redis + RabbitMQ)..."

docker compose up -d mysql redis rabbitmq

log "等待服务健康检查..."
for i in $(seq 1 30); do
    MYSQL_OK=$(docker inspect --format='{{.State.Health.Status}}' oj-mysql 2>/dev/null || echo "starting")
    REDIS_OK=$(docker inspect --format='{{.State.Health.Status}}' oj-redis 2>/dev/null || echo "starting")
    RMQ_OK=$(docker inspect --format='{{.State.Health.Status}}' oj-rabbitmq 2>/dev/null || echo "starting")

    if [ "$MYSQL_OK" = "healthy" ] && [ "$REDIS_OK" = "healthy" ] && [ "$RMQ_OK" = "healthy" ]; then
        break
    fi
    sleep 2
done

log "基础设施全部 healthy"

# ---- 4. 启动后端 ----
info "编译并启动后端 (Spring Boot :8080)..."

cd oj-copliot
./mvnw spring-boot:run "-Dspring-boot.run.profiles=dev" &
BACKEND_PID=$!
cd ..

log "后端启动中 (PID: $BACKEND_PID)"

# ---- 5. 启动前端 ----
info "安装前端依赖并启动 (Vue 3 :5173)..."

cd oj-frontend
if [ ! -d node_modules ]; then
    npm install
fi
npm run dev &
FRONTEND_PID=$!
cd ..

log "前端启动中 (PID: $FRONTEND_PID)"

# ---- 6. 完成 ----
echo ""
echo "  ╔═══════════════════════════════════╗"
echo "  ║       部署完成！                  ║"
echo "  ╠═══════════════════════════════════╣"
echo "  ║  前端:  http://localhost:5173     ║"
echo "  ║  后端:  http://localhost:8080     ║"
echo "  ║  管理:  /system                   ║"
echo "  ║  账号:  admin / 123456            ║"
echo "  ╚═══════════════════════════════════╝"
echo ""

cleanup() {
    echo ""
    warn "正在停止服务..."
    kill $BACKEND_PID 2>/dev/null || true
    kill $FRONTEND_PID 2>/dev/null || true
    log "前后端已停止"
}
trap cleanup EXIT INT TERM

wait
