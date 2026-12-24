import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import 'element-plus/dist/index.css'

import App from './App.vue'
import router from './router'
import './styles/index.css'
import { setConfirmContext } from './utils/confirm'

const app = createApp(App)

app.use(ElementPlus, { locale: zhCn })
for (const [name, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(name, component)
}
app.use(router)
// 命令式确认弹窗（iosConfirm）需要主应用上下文来解析全局组件/图标
setConfirmContext(app._context)
app.mount('#app')
