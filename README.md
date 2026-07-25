<div align="center">
  <img src="screenshots/codelab-logo.png" alt="CodeLab OJ" height="80" />
  <h1>CodeLab OJ</h1>
  <p>在线判题与编程学习平台 — 前后端全栈项目</p>

  [![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.6-brightgreen?logo=springboot)](https://spring.io/projects/spring-boot)
  [![Vue](https://img.shields.io/badge/Vue-3.5-blue?logo=vuedotjs)](https://vuejs.org/)
  [![MySQL](https://img.shields.io/badge/MySQL-8.0-orange?logo=mysql)](https://www.mysql.com/)
  [![Redis](https://img.shields.io/badge/Redis-7-red?logo=redis)](https://redis.io/)
  [![RabbitMQ](https://img.shields.io/badge/RabbitMQ-3-orange?logo=rabbitmq)](https://www.rabbitmq.com/)
  [![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker)](https://www.docker.com/)
  [![Monaco Editor](https://img.shields.io/badge/Monaco-Editor-blueviolet)](https://microsoft.github.io/monaco-editor/)
  [![License](https://img.shields.io/badge/License-MIT-yellow)](LICENSE)
</div>

---

<details open>
<summary><b>📑 目录</b>（点击收起）</summary>
<br>

- [📖 项目简介](#-项目简介)
- [✨ 核心功能](#-核心功能)
  - [判题系统](#判题系统)
  - [竞赛系统](#竞赛系统)
  - [文章社区](#文章社区)
  - [资料库](#资料库)
  - [社交功能](#社交功能)
  - [个人中心](#个人中心)
  - [管理后台](#管理后台)
- [🛠 技术栈](#-技术栈)
- [🏗 架构](#-架构)
- [🚀 快速开始](#-快速开始)
- [📸 界面截图](#-界面截图)
  - [☀️ 亮色模式](#️-亮色模式)
  - [🌙 暗色模式](#-暗色模式)
  - [🛡 管理后台](#-管理后台)
- [📂 项目结构](#-项目结构)
- [🤝 贡献](#-贡献)
- [📄 开源协议](#-开源协议)

</details>

---

## 📖 项目简介

CodeLab OJ 是一个功能完整的在线判题系统，支持多语言代码提交与实时评测、ACM/OI 双赛制竞赛、文章社区、资料库、实时私信等。采用前后端分离架构，判题服务通过 RabbitMQ 异步处理。


---

## ✨ 核心功能

### 判题系统
- 支持 Java / C++ / C / Python / Go 多语言在线提交
- RabbitMQ 异步判题队列，沙箱隔离执行
- 完整评测结果：AC / WA / TLE / MLE / RE / CE
- 测试用例管理、SPJ 自定义判题
- 代码编辑器基于 Monaco Editor

### 竞赛系统
- ACM / OI 双赛制，实时排行榜
- 虚拟参赛（自定义时间模拟真实比赛）
- 比赛公告、题目导航、沉浸式比赛界面
- 报名管理、罚时计算、首杀标记

### 文章社区
- Markdown 富文本编辑器，草稿自动保存
- 分类管理、标签系统、全文搜索
- 审核发布流程、版本历史与恢复
- 点赞、收藏、评论、关注作者

### 资料库
- 多级分类导航、标签云、收藏排行
- 教程 / 文档 / 工具 / 书籍 / 视频分类
- 收藏与排行榜

### 社交功能
- 实时私信（聊天 UI + 表情 + 代码高亮 + 指令系统）
- 关注/粉丝、好友列表
- 讨论区（发帖、评论、点赞/踩、举报）
- 活动 Feed 流

### 个人中心
- 提交热力图、题单管理
- 个人信息编辑、头像上传
- 学习轨迹可视化

### 管理后台
- 用户/题目/比赛/帖子/文章/资料/公告 全量管理
- 批量操作（全选/批量删除）
- 操作日志、系统设置、数据库备份
- 数据分析面板、页面访问追踪

## 🛠 技术栈

| 层级 | 技术 |
|------|------|
| 后端框架 | Spring Boot 4.0.6 + Spring 7 |
| 安全 | JWT 双 Token (Access + Refresh) httpOnly Cookie |
| 数据库 | MySQL 8.0 + JPA/Hibernate + Flyway 迁移 |
| 缓存 | Redis 7 + Spring Cache |
| 消息队列 | RabbitMQ (异步判题) |
| 前端框架 | Vue 3 Composition API + Pinia + Vue Router |
| UI 框架 | Element Plus + 自定义 CSS 变量主题 |
| 编辑器 | Monaco Editor + highlight.js |
| 构建工具 | Maven (后端) + Vite (前端) |
| 部署 | Docker Compose (MySQL + Redis + RabbitMQ) |
| 监控 | Spring Actuator + Prometheus |

## 🏗 架构

```
用户浏览器 (Vue 3 + Vite :5173)
    │
    ├─ /api/* ──► Spring Boot (:8080)
    │                │
    │                ├─ JPA/Hibernate ──► MySQL 8.0
    │                ├─ Redis ──► 缓存 / 验证码 / Session
    │                └─ RabbitMQ Producer
    │                       │
    │                  judge_queue ──► JudgeConsumer
    │                       │          (编译 + 运行 + 判题)
    │                       └──────────► 更新 Submission 结果
    │
    ├─ /ws ──► WebSocket (实时通知 / 私信)
    │
    └─ Docker Compose: mysql + redis + rabbitmq
```

## 🚀 快速开始

### 环境要求
- Java 17+
- Node.js 20+
- Docker Desktop
- Maven 3.9+

### 1. 启动基础设施

```bash
docker compose up -d   # 启动 MySQL + Redis + RabbitMQ
```

### 2. 启动后端

```bash
cd oj-copliot
./mvnw spring-boot:run "-Dspring-boot.run.profiles=dev"
```

### 3. 启动前端

```bash
cd oj-frontend
npm install
npm run dev
```

### 默认账号
- 管理员：`admin` / `admin123`（访问 `/system`）
- 普通用户：自行注册

## 📸 界面截图

### ☀️ 亮色模式

**首页**
<img src="screenshots/home-light.png" alt="首页" width="100%" />

**题目列表**
<img src="screenshots/problems-light.png" alt="题目列表" width="100%" />

**代码编辑**
<img src="screenshots/editor-light.png" alt="代码编辑" width="100%" />

**判题结果**
<img src="screenshots/submission-light.png" alt="判题结果" width="100%" />

**文章社区**
<img src="screenshots/articles-light.png" alt="文章社区" width="100%" />

**文章编写**
<img src="screenshots/new-light.png" alt="文章编写" width="100%" />

**个人中心**
<img src="screenshots/profile-light.png" alt="个人中心" width="100%" />

**消息中心**
<img src="screenshots/messages-light.png" alt="消息中心" width="100%" />

**资料库**
<img src="screenshots/resources-light.png" alt="资料库" width="100%" />

### 🌙 暗色模式

**首页（暗色）**
<img src="screenshots/home-dark.png" alt="首页暗色" width="100%" />

**题目列表（暗色）**
<img src="screenshots/problems-dark.png" alt="题目列表暗色" width="100%" />

**代码编辑 IDE 模式（暗色）**
<img src="screenshots/editor-dark.png" alt="编辑器暗色" width="100%" />

### 🛡 管理后台

**数据面板**
<img src="screenshots/admin-dashboard.png" alt="数据面板" width="100%" />

**用户管理**
<img src="screenshots/admin-users.png" alt="用户管理" width="100%" />

**题目管理**
<img src="screenshots/admin-problems.png" alt="题目管理" width="100%" />

**提交管理**
<img src="screenshots/admin-submissions.png" alt="提交管理" width="100%" />

**资料管理**
<img src="screenshots/admin-resources.png" alt="资料管理" width="100%" />

**系统设置**
<img src="screenshots/admin-settings.png" alt="系统设置" width="100%" />

**操作日志**
<img src="screenshots/admin-logs.png" alt="操作日志" width="100%" />

## 📂 项目结构

```
codelab/
├── oj-copliot/            # Spring Boot 后端
│   └── src/main/java/com/oj/ojcopilot/
│       ├── Controller/    # REST API 控制器
│       ├── Service/       # 业务逻辑（判题/邮件/短信）
│       ├── config/        # Spring 配置（安全/消息队列/缓存）
│       ├── pojo/          # JPA 实体
│       ├── repository/    # Spring Data 仓库
│       ├── dto/           # 数据传输对象
│       ├── enums/         # 枚举类型
│       └── utils/         # 工具类
├── oj-frontend/           # Vue 3 前端
│   └── src/
│       ├── views/         # 页面组件（20+ 页面）
│       │   └── admin/     # 管理后台页面
│       ├── components/    # 共享组件
│       ├── api/           # Axios 接口模块
│       ├── stores/        # Pinia 状态管理
│       ├── composables/   # 组合式函数
│       ├── locales/       # 国际化
│       └── constants/     # 常量
├── docker-compose.yml     # 容器编排
├── seed-data/             # 种子数据
└── scripts/               # 运维脚本
```

## 🤝 贡献

欢迎提交 Issue 和 Pull Request。

## 📄 开源协议

MIT License © 2026 CodeLab OJ
