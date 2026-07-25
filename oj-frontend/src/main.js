import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import { ElMessage } from 'element-plus'
import 'element-plus/dist/index.css'
import App from './App.vue'
import router from './router'
import i18n from './i18n'
import './assets/styles/global.css'
import '@fontsource/inter/400.css'
import '@fontsource/inter/500.css'
import '@fontsource/inter/600.css'
import '@fontsource/inter/700.css'
import '@fontsource/jetbrains-mono/400.css'
import '@fontsource/jetbrains-mono/500.css'

// Monaco worker 配置 — 必须在编辑器创建前设置
// 静态打包在 dist/assets/ 中，Vite 自动注入 <link rel="modulepreload">
import '@/utils/monaco-setup'

const app = createApp(App)
app.use(createPinia())
app.use(router)
app.use(ElementPlus)
app.use(i18n)

// ElMessage 全局单例：新消息自动关闭旧消息
const rawMsg = { success: ElMessage.success, error: ElMessage.error, warning: ElMessage.warning, info: ElMessage.info }
Object.keys(rawMsg).forEach(k => {
  ElMessage[k] = (...args) => { ElMessage.closeAll(); return rawMsg[k](...args) }
})

app.mount('#app')
