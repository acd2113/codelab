<div align="center">
  <img src="screenshots/codelab-logo.png" alt="CodeLab OJ" height="80" />
  <h1>CodeLab OJ-代码实验室</h1>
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
- [📂 项目结构](#-项目结构)
- [🤝 贡献](#-贡献)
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

### 后端

![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.0.6-brightgreen?style=for-the-badge&logo=springboot)
![Spring Security](https://img.shields.io/badge/JWT-双Token-black?style=for-the-badge&logo=jsonwebtokens)
![MySQL](https://img.shields.io/badge/MySQL-8.0-blue?style=for-the-badge&logo=mysql)
![Redis](https://img.shields.io/badge/Redis-7-red?style=for-the-badge&logo=redis)
![RabbitMQ](https://img.shields.io/badge/RabbitMQ-3-orange?style=for-the-badge&logo=rabbitmq)
![Flyway](https://img.shields.io/badge/Flyway-迁移-red?style=for-the-badge&logo=flyway)
![Spring Actuator](https://img.shields.io/badge/Actuator-Prometheus-green?style=for-the-badge&logo=prometheus)

### 前端

![Vue](https://img.shields.io/badge/Vue-3.5-blue?style=for-the-badge&logo=vuedotjs)
![Pinia](https://img.shields.io/badge/Pinia-状态管理-yellow?style=for-the-badge&logo=vuedotjs)
![Element Plus](https://img.shields.io/badge/Element_Plus-UI-blue?style=for-the-badge&logo=element)
![Monaco Editor](https://img.shields.io/badge/Monaco-编辑器-blueviolet?style=for-the-badge&logo=visualstudiocode)
![Tiptap](https://img.shields.io/badge/Tiptap-富文本-black?style=for-the-badge&logo=tiptap)
![ECharts](https://img.shields.io/badge/ECharts-6-red?style=for-the-badge&logo=apacheecharts)
![vue-i18n](https://img.shields.io/badge/vue--i18n-国际化-teal?style=for-the-badge&logo=i18next)

### 构建与部署

![Maven](https://img.shields.io/badge/Maven-3.9-red?style=for-the-badge&logo=apachemaven)
![Vite](https://img.shields.io/badge/Vite-8-purple?style=for-the-badge&logo=vite)
![Docker](https://img.shields.io/badge/Docker_Compose-部署-blue?style=for-the-badge&logo=docker)
![Nginx](https://img.shields.io/badge/Nginx-反向代理-green?style=for-the-badge&logo=nginx)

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

## 🤝 贡献

欢迎提交 Issue 和 Pull Request。

---

## 📄 开源协议

MIT License © 2026 CodeLab OJ

[⬆ 返回顶部](#codelab-oj)
