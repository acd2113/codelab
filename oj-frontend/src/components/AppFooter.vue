<template>
  <footer class="app-footer">
    <div class="footer-inner">
      <p class="footer-quote">"{{ quote }}"</p>
      <div class="footer-bottom">
        <a href="/about" target="_blank" rel="noopener noreferrer" class="footer-link">关于我们</a>
        <span class="footer-sep">&middot;</span>
        <span class="footer-brand">CodeLab</span>
        <span class="footer-sep">&middot;</span>
        <span>代码实验室</span>
        <span class="footer-sep">&middot;</span>
        <span class="footer-dim">&copy; 2026 CodeLab</span>
      </div>
      <p class="footer-notice">本网站部分内容来源于网络，仅供学习与参考。如涉及侵权请联系 <a href="mailto:codelab-acd2113@codelab.com" class="footer-mail">codelab-acd2113@codelab.com</a></p>
    </div>
  </footer>
</template>

<script setup>
const quote = "代码因分享而完整，知识因交流而深刻"
const author = "未知"
</script>

<style scoped>
.app-footer {
  position: relative;
  z-index: 1;
}
.footer-inner {
  max-width: 1200px;
  margin: 0 auto;
  padding: 20px var(--spacing-page) 16px;
  text-align: center;
  font-family: var(--font-ui);
}
.footer-quote {
  font-size: 15px;
  color: var(--color-text-secondary);
  font-style: italic;
  margin: 0 0 6px;
}
.footer-notice {
  font-size: 12px;
  color: var(--color-text-secondary);
  margin: 8px 0 0;
}
.footer-mail {
  color: var(--color-accent);
  text-decoration: none;
}
.footer-mail:hover { text-decoration: underline; }
.footer-bottom {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  font-size: 14px;
  color: var(--color-text-secondary);
  flex-wrap: wrap;
  padding-top: 10px;
}
.footer-brand {
  font-weight: 700;
  background: var(--gradient-brand);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  background-clip: text;
}
.footer-sep { color: var(--color-muted); font-weight: 700; }
.footer-link {
  color: var(--color-text-secondary);
  font-weight: 600;
  text-decoration: none;
  transition: color .15s;
}
.footer-link:hover { color: var(--color-accent); }
.footer-dim { color: var(--color-muted); }
</style>
