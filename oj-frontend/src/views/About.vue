<template>
  <div class="about-page">
    <div class="about-hero">
      <h1 class="about-title">关于 CodeLab</h1>
    </div>

    <div class="about-content">
      <section class="about-section">
        <h2>开发者的话</h2>
        <p>这个网站是我一个人（标准的 Vibe Coding 啦）独立开发的作品。目前还是一名在读大学生。</p>
        <p>做这个OJ的初衷很简单：我自己要刷题、要练算法，顺便也想把学到的 Spring Boot、Vue、Redis、RabbitMQ 这些技术真正落地跑一遍。</p>
        <p>这个网站完全是我一个人在维护，没有团队，所以更新节奏不会很快，可能偶尔会鸽一段时间</p>
        <p>题目也都是从网络上找的，测试用例也是自己写的脚本弄的，不一定全面但一定对，都是用正确答案跑出来的，目前收录的比赛真题还只有一套，会慢慢增加的</p>
        <p>由于本人是纯理科生，前端脑子一点没有，(这前端也很ai吧)，部分页面细节、交互体验可能还不够精致，我会慢慢优化，但如果你遇到了什么 bug 或哪里体验不爽，欢迎随时告诉我。</p>
      </section>

      <section class="about-section">
        <h2>我们是什么</h2>
        <p>CodeLab 是一个在线评测系统（Online Judge，简称 OJ），为编程爱好者、竞赛选手提供高质量的算法练习和比赛环境。</p>
        <p>无论你是准备 ICPC/CCPC 的竞赛选手，还是正在准备技术面试的开发者，或是刚刚入门编程的新手，都能在这里找到适合你的题目。</p>
      </section>

      <section class="about-section">
        <h2>核心特性</h2>
        <div class="features-grid">
          <div class="feature-card">
            <h3>海量题库</h3>
            <p>从入门到竞赛，覆盖动态规划、图论、数据结构、数学、字符串等核心算法领域。</p>
          </div>
          <div class="feature-card">
            <h3>在线判题</h3>
            <p>支持 Java、C++、C、Python、Go 五种语言，Docker 沙箱安全隔离判题，实时返回结果。</p>
          </div>
          <div class="feature-card">
            <h3>比赛系统 <span style="font-weight:400;font-size:12px;color:var(--color-muted)">（开发中）</span></h3>
            <p>ACM/ICPC 和 OI 双模式，支持实时排名、滚榜、公告推送。</p>
          </div>
          <div class="feature-card">
            <h3>讨论社区</h3>
            <p>每道题目专属讨论区，分享题解，交流思路，共同进步。</p>
          </div>
          <div class="feature-card">
            <h3>学习资源</h3>
            <p>算法教程、技术文章、学习资料，系统化整理，按需查阅。</p>
          </div>
          <div class="feature-card">
            <h3>双语支持</h3>
            <p>中英文题目描述自由切换，满足不同用户需求。</p>
          </div>
        </div>
      </section>

      <section class="about-section">
        <h2>技术栈</h2>
        <div class="tech-stack">
          <div class="tech-group">
            <h3>后端</h3>
            <p>Spring Boot 4.0 + MySQL 8 + Redis 7 + RabbitMQ + Docker</p>
          </div>
          <div class="tech-group">
            <h3>前端</h3>
            <p>Vue 3 + Vite + Element Plus + Monaco Editor</p>
          </div>
          <div class="tech-group">
            <h3>基础设施</h3>
            <p>Docker Compose + Nginx + Let's Encrypt SSL</p>
          </div>
        </div>
      </section>

      <section class="about-section">
        <h2>致谢</h2>
        <p>感谢所有开源社区和贡献者。CodeLab 的成长离不开你们的支持。</p>
        <p>本项目的题目均来源于网络，版权归原作者所有，如有任何问题请及时联系（codelab-admin@codelab.chat）。</p>
      </section>

      <section class="about-section">
        <h2>联系我们</h2>
        <p>邮箱：codelab-admin@codelab.chat</p>
        <p>qq邮箱：3358178188@qq.com</p>
        <p>如有任何建议、反馈或合作意向，欢迎随时联系。</p>
      </section>
    </div>
  </div>
</template>

<script setup>
</script>

<style scoped>
.about-page { min-height: calc(100vh - 56px); background: var(--color-bg); }
.about-hero {
  text-align: left;
  padding: 16px 40px;
  background: var(--gradient-brand);
  color: #fff;
}
.about-title { font-size: 22px; font-weight: 700; margin: 0; }
.about-subtitle { font-size: 16px; opacity: 0.85; margin: 0; }
.about-content { padding: 40px 40px 60px; }
.about-section { margin-bottom: 40px; }
.about-section h2 {
  font-size: 22px; font-weight: 700; color: var(--color-text);
  padding-bottom: 10px; border-bottom: 2px solid var(--color-accent); margin-bottom: 18px;
}
.about-section p { font-size: 15px; line-height: 1.8; color: var(--color-text-secondary); margin: 8px 0; }
.features-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 16px; }
.feature-card {
  background: var(--color-card); border: 1px solid var(--color-border);
  border-radius: 8px; padding: 14px 16px; transition: box-shadow .15s;
}
.feature-card:hover { box-shadow: 0 4px 16px rgba(0,0,0,.08); }
.feature-card h3 { font-size: 15px; font-weight: 700; color: var(--color-accent); margin: 0 0 8px; }
.feature-card p { font-size: 13px; color: var(--color-muted); margin: 0; line-height: 1.6; }
.tech-stack { display: flex; gap: 16px; }
.tech-group {
  flex: 1; background: var(--color-card); border: 1px solid var(--color-border);
  border-radius: 10px; padding: 20px;
}
.tech-group h3 { font-size: 14px; font-weight: 700; color: var(--color-accent); margin: 0 0 8px; }
.tech-group p { font-size: 13px; color: var(--color-muted); margin: 0; }
@media (max-width: 700px) {
  .features-grid { grid-template-columns: 1fr 1fr; }
  .tech-stack { flex-direction: column; }
}
</style>
