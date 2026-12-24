import { createVNode, render } from 'vue'
import IosConfirm from '@/components/IosConfirm.vue'

/**
 * 主应用的 appContext（由 main.js 注入）。
 * 命令式挂载的确认弹窗需要它才能解析全局注册的 Element Plus 组件与图标，
 * 否则 el-button / el-icon 会被当作未知自定义元素渲染。
 */
let appContext = null

export function setConfirmContext(context) {
  appContext = context
}

/**
 * 统一确认弹窗入口（iOS 居中窗口，基于 IosModal）。
 *
 * 替代原先分散的 ElMessageBox.confirm：所有确认/删除/退出登录等二次确认
 * 均走同一套居中窗口视觉与交互。
 *
 * 用法：
 *   await iosConfirm({
 *     title: '删除学员',
 *     message: '确定删除选中的 1 名学员吗？此操作不可撤销。',
 *     confirmText: '确认删除',
 *     cancelText: '取消',
 *     tone: 'danger' // 删除类红色；普通确认可用 primary
 *   })
 *
 * 确认 resolve；取消 / 点击遮罩 / Esc reject（Error('cancelled')）。
 */
export function iosConfirm(options = {}) {
  return new Promise((resolve, reject) => {
    const container = document.createElement('div')
    container.setAttribute('data-ios-confirm-host', '')
    document.body.appendChild(container)

    let settled = false
    const cleanup = () => {
      render(null, container)
      container.remove()
    }

    const vnode = createVNode(IosConfirm, {
      ...options,
      onConfirm: () => {
        if (settled) return
        settled = true
        resolve()
      },
      onCancel: () => {
        if (settled) return
        settled = true
        reject(new Error('cancelled'))
      },
      onClosed: cleanup
    })
    if (appContext) vnode.appContext = appContext

    render(vnode, container)
  })
}

export default iosConfirm
