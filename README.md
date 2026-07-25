<div align="center">
  <img src="screenshots/codelab-logo.png" alt="CodeLab OJ" height="80" />
  <h1>CodeLab OJ</h1>
  <p>开源在线判题与编程学习平台 — 前后端分离全栈项目</p>

  [![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.6-brightgreen?logo=springboot)](https://spring.io/projects/spring-boot)
  [![Vue](https://img.shields.io/badge/Vue-3.5-blue?logo=vuedotjs)](https://vuejs.org/)
  [![Java](https://img.shields.io/badge/Java-17%2B-orange?logo=openjdk)](https://openjdk.org/)
  [![MySQL](https://img.shields.io/badge/MySQL-8.0-orange?logo=mysql)](https://www.mysql.com/)
  [![Redis](https://img.shields.io/badge/Redis-7-red?logo=redis)](https://redis.io/)
  [![RabbitMQ](https://img.shields.io/badge/RabbitMQ-3-orange?logo=rabbitmq)](https://www.rabbitmq.com/)
  [![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker)](https://www.docker.com/)
  [![License](https://img.shields.io/badge/License-MIT-yellow)](LICENSE)
</div>

---

## 📑 目录

- [🌟 项目亮点](#-项目亮点)
- [✨ 核心功能](#-核心功能)
- [🛠 技术栈](#-技术栈)
- [🏗 系统架构](#-系统架构)
- [📸 界面预览](#-界面预览)
- [🚀 快速开始](#-快速开始)
- [📦 部署指南](#-部署指南)
- [📂 项目结构](#-项目结构)
- [🤝 贡献指南](#-贡献指南)
- [📄 开源协议](#-开源协议)

---

## 🌟 项目亮点

- **Docker 沙箱判题** — 每次提交在独立容器中编译运行，资源隔离、安全可靠，支持自定义判题镜像
- **ACM / OI 双赛制** — 实时排行榜、罚时计算、首杀标记、虚拟参赛，覆盖竞赛全场景
- **完整社区生态** — 文章、讨论、资料库、实时私信、活动 Feed，不只是判题工具
- **管理后台开箱即用** — 数据面板、全量 CRUD、操作日志、系统设置、数据库备份，一行命令部署
- **亮色 / 暗色双主题** — 全局 CSS 变量驱动，含 Monaco Editor IDE 暗色模式
- **2C2G 即可运行** — 全链路针对低配服务器调优，JVM 256M、MySQL 96M buffer pool、Redis 48M 上限

---

## ✨ 核心功能

### 判题系统

支持 Java、C++、C、Python、Go 五种语言在线提交，Monaco Editor 提供语法高亮与智能补全。提交通过 RabbitMQ 异步入队，JudgeConsumer 在 Docker 沙箱中编译执行并比对输出，杜绝恶意代码影响宿主机。支持标准判题（比对 stdout）与 SPJ 自定义判题，评测结果覆盖 AC、WA、TLE、MLE、RE、CE。

### 竞赛系统

支持 ACM（ICPC 规则，按解题数与罚时排名）和 OI（信息学奥赛规则，每题按得分点计分）两种赛制，排行榜实时更新。提供虚拟参赛功能，用户可自定义开始时间模拟真实比赛节奏。比赛期间支持公告推送、题目导航和沉浸式比赛界面，辅以报名管理、封榜与首杀标记。

### 文章社区

集成 Tiptap 富文本编辑器，支持 Markdown 快捷输入、代码块高亮、数学公式（KaTeX）和图片插入。文章支持分类、标签和全文搜索，发布前可预览并自动保存草稿。提供审核发布流程和版本历史，支持版本间 diff 对比与一键回滚。读者可点赞、收藏、评论，关注作者获取更新推送。

### 资料库

提供教程、文档、工具、书籍、视频五种资料分类，支持多级分类导航与标签云筛选。每条资源独立页面展示详情，读者可收藏和评价，系统基于收藏量生成排行榜。

### 社交功能

基于 WebSocket 的实时私信，聊天 UI 支持表情、代码高亮和斜杠指令。关注机制形成好友网络，讨论区支持发帖、评论、点赞 / 踩和举报。首页 Feed 流聚合关注动态和系统公告，保持用户活跃度。

### 个人中心

提交热力图（基于 ECharts 日历热力图）直观展示刷题活跃度。用户可创建和管理题单，编辑个人资料并上传头像。学习轨迹数据可视化，帮助回顾成长曲线。

### 管理后台

独立管理端入口，覆盖用户、题目、比赛、文章、帖子、资料、公告的全量管理，支持批量操作（全选 / 批量删除）。内置数据面板（总览统计图表）、操作日志审计、系统参数配置和数据库备份功能。页面访问追踪提供 PV/UV 数据，辅助运营决策。

---

## 🛠 技术栈

| 层级 | 技术 |
|------|------|
| 后端框架 | Spring Boot 4.0.6 + Spring Framework 7 |
| 认证安全 | JWT 双 Token（Access + Refresh）httpOnly Cookie，接口限流 |
| 数据库 | MySQL 8.0 + JPA/Hibernate + Flyway 数据库版本迁移 |
| 缓存 | Redis 7 + Spring Cache |
| 消息队列 | RabbitMQ 3（异步判题、邮件发送） |
| 前端框架 | Vue 3 Composition API + Pinia 状态管理 + Vue Router |
| UI 组件库 | Element Plus + 自定义 CSS 变量主题（亮色 / 暗色） |
| 编辑器 | Monaco Editor（代码编辑）+ Tiptap（富文本）+ highlight.js（语法高亮） |
| 图表 | ECharts 6（管理面板、热力图） |
| 国际化 | vue-i18n（中文 / 英文） |
| 构建工具 | Maven 3.9（后端）+ Vite 8（前端） |
| 部署 | Docker Compose 一键部署，Nginx 反向代理 |
| 监控 | Spring Actuator + Prometheus |

---

## 🏗 系统架构

```
浏览器 (Vue 3 + Vite)
    │
    ├─ /api/* ──────► Spring Boot (:8080)
    │                    │
    │                    ├─ JPA/Hibernate ──► MySQL 8.0
    │                    ├─ Redis ──────────► 缓存 / 验证码 / Session
    │                    ├─ RabbitMQ ───────► 判题队列 ──► JudgeConsumer
    │                    │                      │              │
    │                    │                      │     Docker 沙箱（编译 + 运行）
    │                    │                      │              │
    │                    │                      └── 结果回写 ◄──┘
    │                    │
    │                    └─ SMTP ───────────► 邮件通知
    │
    ├─ /ws ─────────► WebSocket (STOMP) ──── 实时通知 / 私信
    │
    └─ Nginx (:80/:443) ──────────────────► 静态资源 + 反向代理
```

---

## 📸 界面预览

### 首页
<img src="screenshots/home-light.png" alt="首页" width="100%" />

### 代码编辑器 & 判题
<img src="screenshots/editor-light.png" alt="代码编辑" width="100%" />
<img src="screenshots/submission-light.png" alt="判题结果" width="100%" />

### 管理后台
<img src="screenshots/admin-dashboard.png" alt="数据面板" width="100%" />

<details>
<summary><b>📸 更多截图（亮色 / 暗色 / 管理功能）</b></summary>
<br>

**题目列表**
<img src="screenshots/problems-light.png" alt="题目列表" width="100%" />

**文章社区**
<img src="screenshots/articles-light.png" alt="文章社区" width="100%" />

**个人中心**
<img src="screenshots/profile-light.png" alt="个人中心" width="100%" />

**消息中心**
<img src="screenshots/messages-light.png" alt="消息中心" width="100%" />

**暗色模式 — 首页**
<img src="screenshots/home-dark.png" alt="首页暗色" width="100%" />

**暗色模式 — IDE**
<img src="screenshots/editor-dark.png" alt="编辑器暗色" width="100%" />

**管理后台 — 用户管理**
<img src="screenshots/admin-users.png" alt="用户管理" width="100%" />

**管理后台 — 题目管理**
<img src="screenshots/admin-problems.png" alt="题目管理" width="100%" />

**管理后台 — 系统设置**
<img src="screenshots/admin-settings.png" alt="系统设置" width="100%" />

**管理后台 — 操作日志**
<img src="screenshots/admin-logs.png.png" alt="操作日志" width="100%" />

</details>

---

## 🚀 快速开始

### 环境要求

| 依赖 | 版本 | 说明 |
|------|------|------|
| Java | 17+ | 后端运行环境 |
| Node.js | 20+ | 前端构建 |
| Maven | 3.9+ | 后端构建 |
| Docker | 24+ | 基础设施容器（MySQL / Redis / RabbitMQ） |

### 1. 克隆项目

```bash
git clone https://github.com/YOUR_USERNAME/codelab-oj.git
cd codelab-oj
```

### 2. 配置环境变量

```bash
cp .env.example .env
```

编辑 `.env`，填入 MySQL、Redis、RabbitMQ 密码和邮件 SMTP 信息。

### 3. 启动基础设施

```bash
docker compose up -d mysql redis rabbitmq
```

等待所有容器 healthy。

### 4. 启动后端

```bash
cd oj-copliot
./mvnw spring-boot:run "-Dspring-boot.run.profiles=dev"
```

### 5. 启动前端

```bash
cd oj-frontend
npm install
npm run dev
```

访问 `http://localhost:5173`，前端自动代理 API 请求到后端 `:8080`。

### 默认账号

| 角色 | 用户名 | 密码 | 入口 |
|------|--------|------|------|
| 管理员 | `admin` | `admin123` | `/system` |
| 普通用户 | 自行注册 | — | `/login` |

---

## 📦 部署指南

### Docker Compose 生产部署（推荐）

完整一键部署，包含 MySQL、Redis、RabbitMQ、后端、前端 Nginx、判题沙箱六个服务，已针对 2C2G 服务器调优资源限制。

```bash
# 1. 配置环境变量
cp .env.example .env
vim .env   # 修改密码、SMTP、JWT_SECRET 等

# 2. 构建并启动全部服务
docker compose up -d --build

# 3. 检查服务状态
docker compose ps
docker compose logs -f backend
```

服务清单：

| 服务 | 端口 | 说明 |
|------|------|------|
| MySQL 8.0 | `127.0.0.1:3306` | 数据库，buffer_pool 96M |
| Redis 7 | `127.0.0.1:6379` | 缓存，内存上限 96M |
| RabbitMQ 3 | `127.0.0.1:5672` / `15672` | 消息队列 + 管理面板 |
| 后端 Spring Boot | `127.0.0.1:8080` | REST API，JVM 256M |
| 前端 Nginx | `80` / `443` | 静态资源 + 反向代理 |
| 判题沙箱 | — | 代码编译执行隔离容器 |

### 启用 HTTPS

```bash
# 将 SSL 证书放入 ssl/ 目录
cp your-cert.pem ssl/fullchain.pem
cp your-key.pem ssl/privkey.pem
docker compose up -d --build frontend
```

### 生产环境检查清单

- [ ] `.env` 中 `JWT_SECRET` 已替换为随机字符串（`openssl rand -base64 32`）
- [ ] `.env` 中 `COOKIE_SECURE=true`
- [ ] `.env` 中 `SWAGGER_ENABLED=false`
- [ ] `.env` 中 `APP_RATE_LIMIT_SKIP_LOCALHOST=false`
- [ ] `.env` 中 `MAINTENANCE_MODE=false`
- [ ] `APP_CORS_ALLOWED_ORIGINS` 已设为生产域名
- [ ] `APP_BASE_URL` 已设为生产域名（影响邮件中的链接）
- [ ] SSL 证书已正确配置
- [ ] MySQL、Redis、RabbitMQ 密码均为强密码

### 数据库迁移

项目使用 Flyway 管理数据库版本，启动时自动执行 `oj-copliot/src/main/resources/db/migration/` 下的 SQL 脚本。首次启动会自动建表并写入初始数据。如需手动执行：

```bash
cd oj-copliot
./mvnw flyway:migrate
```

---

## 📂 项目结构

```
codelab/
├── oj-copliot/                    # Spring Boot 后端
│   ├── src/main/java/com/oj/ojcopilot/
│   │   ├── Controller/            # REST API（24 个控制器）
│   │   ├── Service/               # 业务逻辑 + 判题消费者
│   │   ├── config/                # Security / JWT / RabbitMQ / WebSocket 配置
│   │   ├── pojo/                  # JPA 实体（40+ 实体类）
│   │   ├── repository/            # Spring Data 仓库
│   │   ├── dto/                   # 请求 / 响应 DTO
│   │   ├── enums/                 # 枚举（语言、赛制、判题模式等）
│   │   └── utils/                 # JWT 工具、日志脱敏
│   ├── src/main/resources/
│   │   └── db/migration/          # Flyway 迁移脚本（V1~V16）
│   └── docker/judge/              # 判题沙箱 Dockerfile
├── oj-frontend/                   # Vue 3 前端
│   └── src/
│       ├── views/                 # 页面（20+ 页面）
│       │   └── admin/             # 管理后台（13 个管理页）
│       ├── components/            # 共享组件（20+ 组件）
│       ├── api/                   # Axios 接口模块
│       ├── stores/                # Pinia 状态（user / app / admin）
│       ├── composables/           # 组合式函数（主题 / WebSocket / 快捷键等）
│       ├── locales/               # 国际化（中文 / 英文）
│       └── constants/             # 常量
├── screenshots/                   # 截图
├── docker-compose.yml             # Docker Compose 编排
└── .env.example                   # 环境变量模板
```

---

## 🤝 贡献指南

欢迎任何形式的贡献：Issue 报告、Feature Request、文档改进、PR 提交。

### 贡献流程

1. **Fork** 本仓库
2. 基于 `main` 分支创建 feature 分支：
   ```bash
   git checkout -b feature/your-feature-name
   ```
3. 提交你的改动，commit message 遵循 [Conventional Commits](https://www.conventionalcommits.org/)：
   ```
   feat: add Go language support
   fix: resolve submission timeout in large testcases
   docs: update deployment guide
   ```
4. 确保前后端均能正常启动，无报错
5. 推送到你的 Fork 仓库并提交 **Pull Request**

### 代码规范

- **后端**：遵循 Java 标准命名，Controller 负责路由、Service 负责业务、Repository 负责数据访问。新增实体需配套 Flyway 迁移脚本。
- **前端**：使用 Vue 3 Composition API（`<script setup>`），组件按功能拆分，API 调用统一放在 `api/` 目录下。
- **提交前**：后端 `mvn compile` 通过，前端 `npm run build` 通过。

### Issue 规范

- Bug 报告：提供复现步骤、预期行为、实际行为、环境信息（OS / 浏览器 / Java 版本）
- Feature Request：描述需求场景和期望效果，讨论实现方案后再开工

---

## 📄 开源协议

MIT License © 2026 CodeLab OJ

[⬆ 返回顶部](#codelab-oj)
