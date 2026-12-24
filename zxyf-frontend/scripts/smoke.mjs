#!/usr/bin/env node
/**
 * 前端冒烟测试（可选）。
 *
 * 依赖：本机 Microsoft Edge、已启动后端（127.0.0.1:8080）与前端开发服务器（127.0.0.1:5173）。
 * 通过 Chrome DevTools Protocol 驱动无头 Edge，真实走一遍：
 *   登录（错误密码提示 → 正确密码进入工作台）→ Dock 导航 / 状态胶囊 → 新增员工（含工作经历）→ 按姓名筛选 → 编辑 → 删除；
 *   新增部门 → 编辑 → 删除；
 *   新增班级（学科 / 班主任下拉）→ 按名称筛选 → 编辑 → 尝试删除有学员的班级（后端拒绝并提示）；
 *   新增学员（性别 / 学历 / 班级下拉 / 身份证 / 住址）→ 编辑 → 违纪处理；
 *   删除学员 → 删除班级 → 数据统计页（Dock Popover + 顶部 Tab 联动、员工 / 学员两个分类、深链、前进后退、刷新）→
 *   操作日志页记录与详情 → 退出登录。
 *
 * UI 契约（Dock + 居中 Modal 重构后）：
 *   - 导航为底部 Dock：nav.dock 内 7 个 .dock-item[data-nav]（dashboard|employees|departments|classes|students|reports|logs），
 *     当前项带 .is-active；「数据统计」是 .dock-item--reports 按钮，点击弹出 .dock-popover，
 *     子项 .dock-popover-item[data-tab="employee|student"] 与顶部 Tab 联动；.status-pill 独立于 Dock（非导航项）。
 *   - 所有表单 / 详情弹窗为居中 IosModal：.ios-modal-panel[data-ios-modal]（role=dialog），
 *     含 .ios-modal-header / .ios-modal-title / .ios-modal-close / .ios-modal-body / .ios-modal-footer / .ios-modal-actions；
 *     确认框为 IosConfirm：420 宽、.ios-confirm-body + .ios-confirm-actions（取消 + 确认删除 danger / 退出登录 primary），
 *     点击确认后先关闭动画再从 DOM 移除，随后才发请求 / 刷新。
 *   - 旧结构（.sidebar / .nav-item / .nav-sub-item / .tab-bar / .menu-btn / .el-drawer / .el-dialog / .el-message-box）不应再出现。
 * 稳定性约定：
 *   - 弹窗 / 确认框以「.ios-modal-panel 从 DOM 移除」为关闭判定（等待离场动画，不用固定 sleep 猜时长）；
 *   - 删除 / 编辑后轮询接口直到后端状态生效，并等列表行 / 卡片消失，避免动画未结束就断言；
 *   - el-select 以「可见的 .el-select-dropdown / 选项」判断展开（Element Plus persistent 弹层关闭后仍在 DOM），
 *     展开或选项未命中会重点击重试；统计页 Popover 以打开态断言 .dock-popover-item.is-active，再按 Escape 收起。
 * 覆盖 43 项断言：原 40 项功能覆盖意图（登录 / 员工 / 部门 / 班级 / 学员 CRUD、筛选、违纪、统计双 Tab 与深链 / 前进后退 / 刷新、
 *   日志与详情、退出登录）+ 3 项新布局断言（Dock 7 项与旧结构清理、状态胶囊与状态面板、Dock 点击导航）。
 * 运行：npm run smoke（或 node scripts/smoke.mjs）
 * 建议运行：$env:CDP_PORT=9392; $env:PROFILE_DIR='<task>/.edge-smoke'; node scripts/smoke.mjs
 *
 * 环境变量：EDGE_PATH / BASE_URL / CDP_PORT / PROFILE_DIR / SMOKE_USERNAME / SMOKE_PASSWORD
 */
import { spawn } from 'node:child_process'
import { tmpdir } from 'node:os'
import { join } from 'node:path'

const EDGE = process.env.EDGE_PATH || 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe'
const BASE = process.env.BASE_URL || 'http://127.0.0.1:5173'
const PORT = Number(process.env.CDP_PORT || 9333)
const PROFILE = process.env.PROFILE_DIR || join(tmpdir(), 'zxyf-smoke-edge-profile')
const LOGIN_USERNAME = process.env.SMOKE_USERNAME || 'zhangwuji'
const LOGIN_PASSWORD = process.env.SMOKE_PASSWORD || '123456'

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))
const results = []

function check(name, ok, detail = '') {
  results.push({ name, ok })
  console.log(`${ok ? 'PASS' : 'FAIL'}  ${name}${detail ? `  ${detail}` : ''}`)
}

const edge = spawn(
  EDGE,
  [
    '--headless=new',
    '--disable-gpu',
    '--no-first-run',
    '--no-default-browser-check',
    '--window-size=1440,1000',
    `--remote-debugging-port=${PORT}`,
    `--user-data-dir=${PROFILE}`,
    'about:blank'
  ],
  { stdio: 'ignore' }
)

let ws = null
let seq = 0
const pending = new Map()

async function connect() {
  for (let i = 0; i < 60; i += 1) {
    try {
      const list = await (await fetch(`http://127.0.0.1:${PORT}/json/list`)).json()
      const page = list.find((item) => item.type === 'page')
      if (page) {
        ws = new WebSocket(page.webSocketDebuggerUrl)
        await new Promise((resolve, reject) => {
          ws.addEventListener('open', resolve, { once: true })
          ws.addEventListener('error', reject, { once: true })
        })
        ws.addEventListener('message', (event) => {
          const message = JSON.parse(event.data)
          if (message.id && pending.has(message.id)) {
            const { resolve, reject } = pending.get(message.id)
            pending.delete(message.id)
            if (message.error) reject(new Error(message.error.message))
            else resolve(message.result)
          }
        })
        await send('Page.enable')
        await send('Runtime.enable')
        return
      }
    } catch {
      // 继续等待
    }
    await sleep(250)
  }
  throw new Error('无法连接 Edge DevTools')
}

function send(method, params = {}) {
  const id = ++seq
  return new Promise((resolve, reject) => {
    pending.set(id, { resolve, reject })
    ws.send(JSON.stringify({ id, method, params }))
  })
}

async function evaluate(expression) {
  const response = await send('Runtime.evaluate', {
    expression,
    awaitPromise: true,
    returnByValue: true
  })
  if (response.exceptionDetails) {
    throw new Error(
      `页面脚本异常: ${response.exceptionDetails.text} ${response.exceptionDetails.exception?.description || ''}`
    )
  }
  return response.result.value
}

async function waitFor(expression, timeout = 10000, label = expression) {
  const start = Date.now()
  while (Date.now() - start < timeout) {
    try {
      if (await evaluate(expression)) return true
    } catch {
      // 页面可能尚在导航
    }
    await sleep(150)
  }
  throw new Error(`等待超时: ${label}`)
}

/** 与 waitFor 相同但超时返回 false 而不抛错，用于“预期出现但不阻断后续清理”的提示断言 */
async function waitForSoft(expression, timeout = 8000) {
  const start = Date.now()
  while (Date.now() - start < timeout) {
    try {
      if (await evaluate(expression)) return true
    } catch {
      // 页面可能尚在导航
    }
    await sleep(150)
  }
  return false
}

async function goto(path) {
  await send('Page.navigate', { url: `${BASE}${path}` })
  await waitFor(`document.readyState === 'complete'`, 15000, '页面加载')
  await sleep(900)
}

async function setInput(selector, value) {
  const ok = await evaluate(`(() => {
    const el = document.querySelector(${JSON.stringify(selector)});
    if (!el) return false;
    const proto = el instanceof HTMLTextAreaElement ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
    Object.getOwnPropertyDescriptor(proto, 'value').set.call(el, ${JSON.stringify(value)});
    el.dispatchEvent(new Event('input', { bubbles: true }));
    el.dispatchEvent(new Event('change', { bubbles: true }));
    el.blur();
    return true;
  })()`)
  if (!ok) throw new Error(`未找到输入框: ${selector}`)
  await sleep(150)
}

async function clickButton(text, scope = 'document') {
  const ok = await evaluate(`(() => {
    const root = ${scope};
    const nodes = [...root.querySelectorAll('button')];
    const target = nodes.find((el) => (el.textContent || '').trim().includes(${JSON.stringify(text)}) && !el.disabled);
    if (!target) return false;
    target.click();
    return true;
  })()`)
  if (!ok) throw new Error(`未找到按钮: ${text}`)
  await sleep(300)
}

/**
 * 当前可见的下拉弹层 / 选项。
 * Element Plus el-select 的下拉挂载在 body（persistent 默认 true，关闭后仍留在 DOM 中隐藏），
 * 因此不能只看 .el-select-dropdown__item 是否存在，需要判断所在 popper 与自身是否真的可见。
 */
const visibleSelectDropdown = `(() => {
  const dropdowns = [...document.querySelectorAll('.el-select-dropdown')];
  return dropdowns.some((el) => {
    const popper = el.closest('.el-popper') || el;
    const popperStyle = getComputedStyle(popper);
    if (popperStyle.display === 'none' || popperStyle.visibility === 'hidden') return false;
    if (popper.getClientRects().length === 0) return false;
    const style = getComputedStyle(el);
    if (style.display === 'none' || style.visibility === 'hidden') return false;
    return el.getClientRects().length > 0;
  });
})()`

const visibleSelectOptions = `[...document.querySelectorAll('.el-select-dropdown__item')].filter((el) => {
  const popper = el.closest('.el-popper') || el;
  const popperStyle = getComputedStyle(popper);
  if (popperStyle.display === 'none' || popperStyle.visibility === 'hidden') return false;
  if (popper.getClientRects().length === 0) return false;
  const style = getComputedStyle(el);
  if (style.display === 'none' || style.visibility === 'hidden') return false;
  return el.getClientRects().length > 0;
})`

/** 按表单项 label 定位并点击 el-select 的 .el-select__wrapper */
async function clickSelectWrapper(label) {
  return evaluate(`(() => {
    const items = [...document.querySelectorAll('.el-form-item')];
    const item = items.find((el) => ((el.querySelector('.el-form-item__label')?.textContent || '').trim()) === ${JSON.stringify(label)});
    const wrapper = item?.querySelector('.el-select__wrapper');
    if (!wrapper) return false;
    wrapper.click();
    return true;
  })()`)
}

/** 下拉异常时的诊断信息（展开态 / 各弹层与选项文本），仅拼进失败信息 */
async function selectDiagnostics(label) {
  return evaluate(`(() => {
    const items = [...document.querySelectorAll('.el-form-item')];
    const item = items.find((el) => ((el.querySelector('.el-form-item__label')?.textContent || '').trim()) === ${JSON.stringify(label)});
    const wrapper = item?.querySelector('.el-select__wrapper');
    return JSON.stringify({
      wrapperFound: Boolean(wrapper),
      expanded: wrapper?.querySelector('input')?.getAttribute('aria-expanded') ?? null,
      dropdowns: [...document.querySelectorAll('.el-select-dropdown')].map((el) => {
        const popper = el.closest('.el-popper') || el;
        return {
          display: getComputedStyle(el).display,
          popperDisplay: getComputedStyle(popper).display,
          rects: el.getClientRects().length,
          items: [...el.querySelectorAll('.el-select-dropdown__item')].map((opt) => (opt.textContent || '').trim())
        };
      })
    });
  })()`)
}

/**
 * 点击表单项中的下拉框并确保弹层真正展开。
 * 偶发首次点击被过渡/重渲染吞掉（弹层未出现），这里以「出现可见的 .el-select-dropdown」为准，
 * 未展开则重新点击重试，避免后续找不到选项。
 */
async function openSelect(label, attempts = 3) {
  for (let attempt = 0; attempt < attempts; attempt += 1) {
    const clicked = await clickSelectWrapper(label)
    if (!clicked) throw new Error(`未找到下拉框: ${label}`)
    const start = Date.now()
    let visible = false
    while (Date.now() - start < 2000) {
      if (await evaluate(visibleSelectDropdown)) {
        visible = true
        break
      }
      await sleep(100)
    }
    if (visible) {
      await sleep(150)
      return
    }
    // 未看到弹层：若该下拉其实已处于展开态（只是弹层没出现），先点一次收起，下一轮再重新展开
    const expanded = await evaluate(`(() => {
      const items = [...document.querySelectorAll('.el-form-item')];
      const item = items.find((el) => ((el.querySelector('.el-form-item__label')?.textContent || '').trim()) === ${JSON.stringify(label)});
      return item?.querySelector('.el-select__wrapper input')?.getAttribute('aria-expanded') === 'true';
    })()`)
    if (expanded) {
      await clickSelectWrapper(label)
      await sleep(200)
    }
    await sleep(200)
  }
  throw new Error(`下拉框未能展开: ${label}（${await selectDiagnostics(label)}）`)
}

/** 在已展开的下拉中轮询并点击指定选项（兼容部门/班级/班主任等动态加载的选项） */
async function pickVisibleOption(optionText, timeout = 5000) {
  const start = Date.now()
  while (Date.now() - start < timeout) {
    const picked = await evaluate(`(() => {
      const items = ${visibleSelectOptions};
      const target = items.find((el) => (el.textContent || '').trim() === ${JSON.stringify(optionText)});
      if (!target) return false;
      target.click();
      return true;
    })()`)
    if (picked) return true
    await sleep(150)
  }
  return false
}

async function chooseSelect(label, optionText) {
  for (let attempt = 0; attempt < 3; attempt += 1) {
    await openSelect(label)
    if (await pickVisibleOption(optionText)) {
      await sleep(250)
      return
    }
    // 弹层已展开但未命中选项（例如被外部点击关闭）：先收起，下一轮重新展开再试
    await clickSelectWrapper(label)
    await sleep(250)
  }
  throw new Error(`未找到下拉选项: ${optionText}（${await selectDiagnostics(label)}）`)
}

/** 打开下拉框并选择第一个可见选项（班主任等动态列表无法预知具体员工姓名时使用） */
async function chooseSelectFirst(label) {
  for (let attempt = 0; attempt < 3; attempt += 1) {
    await openSelect(label)
    const start = Date.now()
    let picked = false
    while (Date.now() - start < 3000 && !picked) {
      picked = await evaluate(`(() => {
        const items = ${visibleSelectOptions};
        const target = items.find((el) => (el.textContent || '').trim().length > 0);
        if (!target) return false;
        target.click();
        return true;
      })()`)
      if (!picked) await sleep(150)
    }
    if (picked) {
      await sleep(250)
      return
    }
    await clickSelectWrapper(label)
    await sleep(250)
  }
  throw new Error(`下拉框没有可选项: ${label}（${await selectDiagnostics(label)}）`)
}

/** 点击表单项中的单选项（el-radio-button 分段控件），如 性别=女、是否毕业=是 */
async function chooseRadio(label, optionText) {
  const ok = await evaluate(`(() => {
    const items = [...document.querySelectorAll('.el-form-item')];
    const item = items.find((el) => ((el.querySelector('.el-form-item__label')?.textContent || '').trim()) === ${JSON.stringify(label)});
    const target = item && [...item.querySelectorAll('.el-radio-button')].find((el) => (el.textContent || '').trim() === ${JSON.stringify(optionText)});
    if (!target) return false;
    // 点击分段控件可见的 label 文本；若未选中，兜底再点原生 radio input
    (target.querySelector('.el-radio-button__inner') || target).click();
    return true;
  })()`)
  if (!ok) throw new Error(`未找到单选项: ${label} / ${optionText}`)
  await sleep(250)
  const checked = await evaluate(`(() => {
    const items = [...document.querySelectorAll('.el-form-item')];
    const item = items.find((el) => ((el.querySelector('.el-form-item__label')?.textContent || '').trim()) === ${JSON.stringify(label)});
    const target = item && [...item.querySelectorAll('.el-radio-button')].find((el) => (el.textContent || '').trim() === ${JSON.stringify(optionText)});
    const input = target?.querySelector('input[type="radio"]');
    if (!input) return false;
    if (input.checked) return true;
    input.click();
    return true;
  })()`)
  if (!checked) throw new Error(`单选项未生效: ${label} / ${optionText}`)
  await sleep(200)
}

function rowButton(needle, buttonText) {
  return `(() => {
    const row = [...document.querySelectorAll('.el-table__row')].find((el) => (el.innerText || '').includes(${JSON.stringify(needle)}));
    if (!row) return false;
    const button = [...row.querySelectorAll('button')].find((el) => (el.textContent || '').trim() === ${JSON.stringify(buttonText)});
    if (!button) return false;
    button.click();
    return true;
  })()`
}

/* ------------------------------------------------------------------ *
 * 居中 Modal / 统一确认框断言辅助（Dock + IosModal 重构后的 DOM 契约）
 * ------------------------------------------------------------------ */

/** IosModal / IosConfirm 打开时存在 .ios-modal-panel（data-ios-modal），关闭动画结束后从 DOM 移除 */
const modalOpen = `Boolean(document.querySelector('.ios-modal-panel[data-ios-modal]'))`
const modalHidden = `!document.querySelector('.ios-modal-panel')`

/** 读取当前居中弹窗的结构信息（用于断言 IosModal 契约：三段式、宽度、关闭按钮、Footer 按钮等） */
const readIosModal = `(() => {
  const panel = document.querySelector('.ios-modal-panel[data-ios-modal]');
  if (!panel) return null;
  return {
    title: (panel.querySelector('.ios-modal-title')?.textContent || '').trim(),
    role: panel.getAttribute('role') || '',
    width: panel.style.getPropertyValue('--ios-modal-width') || '',
    header: Boolean(panel.querySelector('.ios-modal-header')),
    body: Boolean(panel.querySelector('.ios-modal-body')),
    footer: Boolean(panel.querySelector('.ios-modal-footer')),
    close: Boolean(panel.querySelector('.ios-modal-close')),
    actions: [...panel.querySelectorAll('.ios-modal-actions button')].map((el) => (el.textContent || '').trim()),
    legacy: Boolean(document.querySelector('.el-drawer, .el-dialog, .el-message-box, .el-overlay'))
  };
})()`

/** 等待业务表单 / 详情居中弹窗打开（标题匹配 + role=dialog） */
async function waitIosModal(title, timeout = 8000) {
  await waitFor(
    `(() => {
      const panel = document.querySelector('.ios-modal-panel[data-ios-modal]');
      if (!panel) return false;
      const text = (panel.querySelector('.ios-modal-title')?.textContent || '').trim();
      return text.includes(${JSON.stringify(title)}) && panel.getAttribute('role') === 'dialog';
    })()`,
    timeout,
    `居中弹窗「${title}」`
  )
}

/** 等待弹窗关闭：以 .ios-modal-panel 从 DOM 移除为准（Vue Transition 离场动画约 0.3-0.8s） */
async function waitIosModalClosed(label = '居中弹窗关闭', timeout = 10000) {
  await waitFor(modalHidden, timeout, label)
  await sleep(120)
}

/**
 * 等待弹窗内详情加载遮罩消失。
 * 编辑回显是异步请求：部门编辑会先用列表数据预填表单再拉详情，若不等待回显完成，
 * 请求返回时会把之后 setInput 的新值覆盖回旧值，导致“保存修改”实际提交旧数据。
 */
async function waitIosModalIdle(timeout = 8000) {
  await waitFor(
    `(() => {
      const mask = document.querySelector('.ios-modal-panel .el-loading-mask');
      return !mask || getComputedStyle(mask).display === 'none';
    })()`,
    timeout,
    '弹窗详情加载完成'
  )
  await sleep(120)
}

/**
 * 统一确认框（iosConfirm → IosConfirm → IosModal）：
 * 等待 .ios-confirm-body / .ios-confirm-actions，点击动作区文本匹配的按钮；
 * 确认结果在关闭动画（after-leave）后才回调，因此这里等待确认框从 DOM 移除后再返回。
 * 返回确认框信息（标题 / 宽度 / 按钮列表 / danger|primary / 是否残留旧 .el-message-box），供断言使用。
 */
async function confirmInModal(buttonText) {
  await waitFor(
    `Boolean(document.querySelector('.ios-confirm-body')) && Boolean(document.querySelector('.ios-confirm-actions'))`,
    8000,
    '统一确认弹窗（iosConfirm）'
  )
  const info = await evaluate(`(() => {
    const panel = document.querySelector('.ios-modal-panel[data-ios-modal]');
    const confirmBody = document.querySelector('.ios-confirm-body');
    const host = confirmBody?.closest('.ios-modal-panel') || panel;
    if (!host) return null;
    const actions = host.querySelector('.ios-confirm-actions');
    const buttons = [...(actions?.querySelectorAll('button') || [])];
    const button = buttons.find((el) => (el.textContent || '').trim() === ${JSON.stringify(buttonText)} && !el.disabled);
    const result = {
      title: (host.querySelector('.ios-modal-title')?.textContent || '').trim(),
      role: host.getAttribute('role') || '',
      width: host.style.getPropertyValue('--ios-modal-width') || '',
      buttons: buttons.map((el) => (el.textContent || '').trim()),
      clicked: Boolean(button),
      dangerButton: Boolean(button?.classList.contains('el-button--danger')),
      primaryButton: Boolean(button?.classList.contains('el-button--primary')),
      legacyMessageBox: Boolean(document.querySelector('.el-message-box, .el-message-box__wrapper'))
    };
    if (button) button.click();
    return result;
  })()`)
  if (!info?.clicked) throw new Error(`确认弹窗按钮未找到: ${buttonText}（${JSON.stringify(info)}）`)
  await waitFor(`!document.querySelector('.ios-confirm-body')`, 6000, '确认弹窗关闭')
  await sleep(120)
  return info
}

/* ------------------------------------------------------------------ *
 * 数据统计 Dock Popover 辅助（.dock-item--reports → .dock-popover）
 * ------------------------------------------------------------------ */

async function openReportsPopover() {
  await waitFor(`Boolean(document.querySelector('.dock-item--reports'))`, 5000, '数据统计 Dock 入口')
  const alreadyOpen = await evaluate(`Boolean(document.querySelector('.dock-popover[data-reports-popover]'))`)
  if (!alreadyOpen) {
    await evaluate(`document.querySelector('.dock-item--reports').click()`)
  }
  await waitFor(
    `Boolean(document.querySelector('.dock-popover[data-reports-popover] .dock-popover-item'))`,
    5000,
    '数据统计 Popover 展开'
  )
  await sleep(150)
}

async function closeReportsPopover() {
  if (await evaluate(`Boolean(document.querySelector('.dock-popover'))`)) {
    // Escape 由 AppLayout 的全局 keydown 处理：关闭 Popover 并把焦点还给 Dock 按钮
    await evaluate(`window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }))`)
    await waitFor(`!document.querySelector('.dock-popover')`, 5000, '数据统计 Popover 收起')
  }
}

async function readReportsPopover() {
  return evaluate(`(() => {
    const popover = document.querySelector('.dock-popover[data-reports-popover]');
    const items = [...(popover?.querySelectorAll('.dock-popover-item') || [])];
    return {
      open: Boolean(popover),
      role: popover?.getAttribute('role') || '',
      tabs: items.map((el) => el.getAttribute('data-tab')),
      labels: items.map((el) => (el.querySelector('strong')?.textContent || '').trim()),
      active: items.filter((el) => el.classList.contains('is-active')).map((el) => el.getAttribute('data-tab')),
      reportsDockActive: document.querySelector('.dock-item[data-nav="reports"]')?.classList.contains('is-active') || false,
      reportsDockExpanded: document.querySelector('.dock-item--reports')?.getAttribute('aria-expanded') === 'true'
    };
  })()`)
}

const EMP_NAME = '冒烟测试'
const EMP_NAME_EDIT = '冒烟测试改'
const EMP_USERNAME = 'smoketest'
const EMP_PHONE = '13900009999'
const DEPT_NAME = '冒烟测试部'
const DEPT_NAME_EDIT = '冒烟测试处'
// 班级 / 学员冒烟数据：名称统一使用“冒烟”前缀，清理时先删学员再删班级
const CLASS_NAME = '冒烟测试班'
const CLASS_NAME_EDIT = '冒烟测试班改'
const STUDENT_NAME = '冒烟学员'
const STUDENT_NAME_EDIT = '冒烟学员改'
const STUDENT_NO = 'SMOKE2026001'
const STUDENT_PHONE = '13900008888'
const STUDENT_ID_CARD = '110101200001010011'
const STUDENT_ADDRESS = '冒烟测试住址'

/** 生成 yyyy-MM-dd 的本地日期字符串（相对今天偏移 offsetDays 天） */
function isoDate(offsetDays = 0) {
  const date = new Date()
  date.setDate(date.getDate() + offsetDays)
  const pad = (value) => String(value).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

// 开班日期设为未来，保证新增班级状态为“未开班”（当天 < beginDate）
const CLASS_BEGIN = isoDate(10)
const CLASS_END = isoDate(200)

let apiToken = ''

/** 通过接口登录，获取冒烟测试专用令牌（用于清理与断言请求） */
async function apiLogin(username = LOGIN_USERNAME, password = LOGIN_PASSWORD) {
  const response = await fetch(`${BASE}/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password })
  })
  const body = await response.json()
  if (body?.code !== 1 || !body.data?.token) {
    throw new Error(`接口登录失败: ${body?.msg || response.status}`)
  }
  apiToken = body.data.token
  return body.data
}

async function api(path, options = {}) {
  const headers = { ...(options.headers || {}) }
  if (apiToken) headers.token = apiToken
  const response = await fetch(`${BASE}${path}`, { ...options, headers })
  return response.json()
}

/** 轮询接口直到满足条件（等待确认框关闭动画 → 删除/更新请求 → 列表刷新后的后端状态） */
async function waitApi(path, predicate, timeout = 10000, label = path) {
  const start = Date.now()
  let last = null
  let lastError = null
  while (Date.now() - start < timeout) {
    try {
      last = await api(path)
      lastError = null
      if (predicate(last)) return last
    } catch (error) {
      lastError = error
    }
    await sleep(200)
  }
  if (lastError) throw lastError
  return last
}

async function cleanupTestData() {
  // 清理顺序必须是先学员后班级：班级下存在学员时后端会拒绝删除
  const students = await api('/students?page=1&pageSize=100')
  const studentIds = (students.data?.rows || [])
    .filter((row) => [STUDENT_NAME, STUDENT_NAME_EDIT].includes(row.name) || row.no === STUDENT_NO)
    .map((row) => row.id)
  if (studentIds.length) {
    await api(`/students/${studentIds.join(',')}`, { method: 'DELETE' })
  }
  const classes = await api('/clazzs?page=1&pageSize=100')
  for (const row of classes.data?.rows || []) {
    if (row.name === CLASS_NAME || row.name === CLASS_NAME_EDIT) {
      await api(`/clazzs/${row.id}`, { method: 'DELETE' })
    }
  }

  for (const name of [EMP_NAME, EMP_NAME_EDIT]) {
    const list = await api(`/emps?name=${encodeURIComponent(name)}&page=1&pageSize=50`)
    const ids = (list.data?.rows || [])
      .filter((row) => row.username === EMP_USERNAME || row.phone === EMP_PHONE)
      .map((row) => row.id)
    if (ids.length) {
      await api(`/emps?ids=${ids.join(',')}`, { method: 'DELETE' })
    }
  }
  const depts = await api('/depts')
  for (const dept of depts.data || []) {
    if (dept.name === DEPT_NAME || dept.name === DEPT_NAME_EDIT) {
      await api(`/depts?id=${dept.id}`, { method: 'DELETE' })
    }
  }
}

async function main() {
  await connect()

  /* ---------- 登录 ---------- */
  // 清除可能残留的登录态，确保从未登录状态开始
  await goto('/login')
  await evaluate('window.localStorage.removeItem("zxyf_auth")')

  // 未登录访问工作台应被路由守卫重定向到登录页
  await goto('/')
  await waitFor(`location.pathname === '/login'`, 8000, '未登录重定向登录页')
  await waitFor(`Boolean(document.querySelector('input[placeholder="请输入用户名"]'))`, 8000, '登录页')
  check('未登录访问工作台：跳转到登录页', true)

  // 错误密码：返回业务失败并展示“用户名或密码错误”
  await setInput('input[placeholder="请输入用户名"]', LOGIN_USERNAME)
  await setInput('input[placeholder="请输入密码"]', 'wrong-password')
  await clickButton('登录')
  await waitFor(`Boolean(document.querySelector('.login-error'))`, 8000, '登录失败提示')
  check(
    '登录失败：显示“用户名或密码错误”',
    await evaluate(`(document.querySelector('.login-error')?.innerText || '').includes('用户名或密码错误')`)
  )

  // 正确密码：登录成功并进入工作台
  await setInput('input[placeholder="请输入密码"]', LOGIN_PASSWORD)
  await clickButton('登录')
  await waitFor(`location.pathname === '/'`, 10000, '登录后跳转概览')
  await waitFor(`Boolean(document.querySelector('.app-shell'))`, 8000, '工作台布局')
  check(
    '登录成功：进入工作台并显示当前员工',
    await evaluate(`(document.querySelector('.user-name')?.textContent || '').trim().length > 0`)
  )

  /* ---------- Dock 导航（新布局契约） ---------- */
  await waitFor(`Boolean(document.querySelector('nav.dock'))`, 8000, '底部 Dock 渲染')
  const dockInfo = await evaluate(`(() => {
    const dock = document.querySelector('nav.dock');
    const items = [...document.querySelectorAll('nav.dock .dock-item')];
    const reports = document.querySelector('.dock-item--reports');
    const pill = document.querySelector('.status-pill');
    return {
      dock: Boolean(dock),
      ariaLabel: dock?.getAttribute('aria-label') || '',
      keys: items.map((el) => el.getAttribute('data-nav')),
      labels: items.map((el) => (el.querySelector('.dock-text')?.textContent || '').trim()),
      active: (document.querySelector('nav.dock .dock-item.is-active')?.getAttribute('data-nav') || ''),
      activeCount: document.querySelectorAll('nav.dock .dock-item.is-active').length,
      reportsTag: reports?.tagName || '',
      reportsHaspopup: reports?.getAttribute('aria-haspopup') || '',
      reportsExpanded: reports?.getAttribute('aria-expanded') ?? '',
      pillExists: Boolean(pill),
      pillInDock: Boolean(pill && dock && dock.contains(pill)),
      pillInStatus: Boolean(pill && pill.closest('.dock-status')),
      legacyCount: document.querySelectorAll('.sidebar, .nav-item, .nav-sub-item, .tab-bar, .menu-btn, .el-drawer, .el-dialog, .el-message-box').length
    };
  })()`)
  check(
    'Dock 导航：7 个导航项 + 数据统计 Popover 入口 + 状态胶囊独立，旧侧栏/抽屉/对话框/MessageBox 已移除',
    dockInfo.dock &&
      dockInfo.ariaLabel === '主导航' &&
      JSON.stringify(dockInfo.keys) === JSON.stringify(['dashboard', 'employees', 'departments', 'classes', 'students', 'reports', 'logs']) &&
      dockInfo.labels.length === 7 &&
      dockInfo.labels[0] === '概览' &&
      dockInfo.labels[5] === '数据统计' &&
      dockInfo.active === 'dashboard' &&
      dockInfo.activeCount === 1 &&
      dockInfo.reportsTag === 'BUTTON' &&
      dockInfo.reportsHaspopup === 'menu' &&
      dockInfo.reportsExpanded === 'false' &&
      dockInfo.pillExists &&
      !dockInfo.pillInDock &&
      dockInfo.pillInStatus &&
      dockInfo.legacyCount === 0,
    JSON.stringify(dockInfo)
  )

  /* ---------- 状态胶囊（Dock 旁，不在导航内） ---------- */
  await waitFor(`Boolean(document.querySelector('.status-pill.online'))`, 10000, '服务状态胶囊在线')
  await evaluate(`document.querySelector('.status-pill').click()`)
  await waitFor(`Boolean(document.querySelector('.status-panel'))`, 6000, '状态面板展开')
  await sleep(200)
  const statusInfo = await evaluate(`(() => {
    const panel = document.querySelector('.status-panel');
    const pill = document.querySelector('.status-pill');
    return {
      open: Boolean(panel),
      expanded: pill?.getAttribute('aria-expanded') === 'true',
      online: pill?.classList.contains('online') || false,
      role: panel?.getAttribute('role') || '',
      stats: [...document.querySelectorAll('.status-panel [data-stat]')].map((el) => el.getAttribute('data-stat')),
      text: panel?.innerText || ''
    };
  })()`)
  check(
    '状态胶囊：展开状态面板展示服务状态 / MySQL / 员工·部门·班级·学员四项统计',
    statusInfo.open &&
      statusInfo.expanded &&
      statusInfo.online &&
      statusInfo.role === 'dialog' &&
      JSON.stringify(statusInfo.stats) === JSON.stringify(['empCount', 'departmentCount', 'clazzCount', 'studentCount']) &&
      statusInfo.text.includes('运行正常') &&
      statusInfo.text.includes('MySQL') &&
      statusInfo.text.includes('已连接') &&
      ['员工', '部门', '班级', '学员'].every((label) => statusInfo.text.includes(label)),
    JSON.stringify({ stats: statusInfo.stats, online: statusInfo.online, expanded: statusInfo.expanded })
  )
  // 再点一次状态胶囊收起面板（等待离场动画结束）
  await evaluate(`document.querySelector('.status-pill').click()`)
  await waitFor(`!document.querySelector('.status-panel')`, 5000, '状态面板收起')

  /* ---------- Dock 点击导航 ---------- */
  await evaluate(`document.querySelector('.dock-item[data-nav="employees"]').click()`)
  await waitFor(`location.pathname === '/employees' && Boolean(document.querySelector('.employees-page'))`, 8000, 'Dock 点击跳转员工管理')
  const dockNav = await evaluate(`({
    path: location.pathname,
    active: document.querySelector('nav.dock .dock-item.is-active')?.getAttribute('data-nav') || '',
    activeCount: document.querySelectorAll('nav.dock .dock-item.is-active').length,
    crumb: (document.querySelector('.crumb-current')?.textContent || '').trim(),
    legacySidebar: Boolean(document.querySelector('.sidebar, .nav-item, .nav-sub-item, .tab-bar, .menu-btn'))
  })`)
  check(
    'Dock 导航：点击「员工管理」跳转并高亮当前项（面包屑同步）',
    dockNav.path === '/employees' &&
      dockNav.active === 'employees' &&
      dockNav.activeCount === 1 &&
      dockNav.crumb === '员工管理' &&
      !dockNav.legacySidebar,
    JSON.stringify(dockNav)
  )

  await apiLogin()
  await cleanupTestData()

  /* ---------- 员工：新增 ---------- */
  await goto('/employees?action=create')
  await waitIosModal('添加员工')
  await sleep(600)
  const empModal = await evaluate(readIosModal)
  await setInput('input[placeholder="请输入 2-10 位姓名"]', EMP_NAME)
  await setInput('input[placeholder="2-20 位字母"]', EMP_USERNAME)
  await setInput('input[placeholder="请输入 11 位手机号"]', EMP_PHONE)
  await chooseSelect('所属部门', '教研部')
  await chooseSelect('职位', '讲师')
  await clickButton('添加经历')
  await waitFor(`document.querySelectorAll('.expr-card').length === 1`, 5000, '工作经历卡片')
  await setInput('input[placeholder="请输入公司名称"]', '前端冒烟测试公司')
  await setInput('input[placeholder="请输入工作职位"]', '测试工程师')
  await setInput('input[placeholder="请选择开始日期"]', '2020-01-01')
  await setInput('input[placeholder="至今（可不填）"]', '2021-01-01')
  await clickButton('创建员工')
  await waitIosModalClosed('创建员工弹窗关闭')
  const empCreatedShown = await waitForSoft(`document.body.innerText.includes(${JSON.stringify(EMP_NAME)})`, 8000)
  check(
    '创建员工：IosModal（720 居中、Header/Body/Footer）提交后关闭并刷新列表',
    empCreatedShown &&
      empModal?.title.includes('添加员工') &&
      empModal.role === 'dialog' &&
      empModal.width === '720px' &&
      empModal.header &&
      empModal.body &&
      empModal.footer &&
      empModal.close &&
      JSON.stringify(empModal.actions) === JSON.stringify(['取消', '创建员工']) &&
      !empModal.legacy,
    JSON.stringify(empModal)
  )

  const defaultLogin = await fetch(`${BASE}/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username: EMP_USERNAME, password: '123456' })
  }).then((response) => response.json())
  check(
    '新员工默认密码 123456：可登录',
    defaultLogin.code === 1 && Boolean(defaultLogin.data?.token)
  )

  const list = await waitApi(
    `/emps?name=${encodeURIComponent(EMP_NAME)}&page=1&pageSize=10`,
    (response) => response.code === 1 && response.data?.rows?.[0]?.name === EMP_NAME,
    8000,
    '新增员工写入后端'
  )
  const created = list.data?.rows?.[0]
  check('创建员工：后端已保存', list.code === 1 && created?.name === EMP_NAME)
  if (created) {
    const detail = await api(`/emps/${created.id}`)
    check(
      '创建员工：部门/职位/工作经历正确',
      detail.code === 1 &&
        detail.data?.deptName === '教研部' &&
        detail.data?.job === 2 &&
        detail.data?.exprList?.length === 1 &&
        detail.data.exprList[0].company === '前端冒烟测试公司'
    )
  }

  /* ---------- 员工：筛选 ---------- */
  await setInput('#emp-name-filter', EMP_NAME)
  await evaluate(`(() => {
    const el = document.querySelector('#emp-name-filter');
    el.dispatchEvent(new KeyboardEvent('keyup', { key: 'Enter', bubbles: true }));
  })()`)
  let filteredRows = 0
  for (let i = 0; i < 30; i += 1) {
    filteredRows = await evaluate(`[...document.querySelectorAll('.el-table__row')].filter((r) => r.offsetParent !== null).length`)
    if (filteredRows === 1) break
    await sleep(200)
  }
  check('按姓名筛选：仅剩 1 条结果', filteredRows === 1, `实际 ${filteredRows} 条`)

  // 重置后列表恢复完整：筛选框清空、可见行数 = min(10, 总数)、徽标总数 = 接口 total
  await clickButton('重置')
  let resetOk = false
  let resetDetail = ''
  for (let i = 0; i < 30; i += 1) {
    const badgeTotal = await evaluate(`(() => {
      const badge = document.querySelector('.count-badge')?.textContent || '';
      return Number(badge.replace(/[^0-9]/g, ''));
    })()`)
    const apiTotal = (await api('/emps?page=1&pageSize=10')).data?.total ?? -1
    const filterValue = await evaluate(`document.querySelector('#emp-name-filter')?.value ?? ''`)
    const rows = await evaluate(`[...document.querySelectorAll('.el-table__row')].filter((r) => r.offsetParent !== null).length`)
    resetOk = filterValue === '' && badgeTotal > 0 && badgeTotal === apiTotal && rows === Math.min(10, apiTotal)
    resetDetail = `badge=${badgeTotal} apiTotal=${apiTotal} rows=${rows} filter=${JSON.stringify(filterValue)}`
    if (resetOk) break
    // 若其它验证脚本并发增删员工，UI 列表快照与接口 total 会短暂不一致：点页面「刷新」重新拉取后再比对
    if (i >= 1 && i % 3 === 0 && filterValue === '') {
      await evaluate(`(() => {
        const button = [...document.querySelectorAll('.employees-page .page-actions button')].find((el) => (el.textContent || '').includes('刷新'));
        if (!button || button.disabled || button.classList.contains('is-loading')) return false;
        button.click();
        return true;
      })()`)
    }
    await sleep(250)
  }
  check('重置筛选：恢复完整列表', resetOk, resetDetail)

  /* ---------- 员工：编辑 ---------- */
  await waitFor(`document.body.innerText.includes(${JSON.stringify(EMP_NAME)})`, 8000, '新员工出现在列表')
  await evaluate(rowButton(EMP_NAME, '编辑'))
  await waitIosModal('编辑员工')
  await waitIosModalIdle()
  const empEditModal = await evaluate(readIosModal)
  await waitFor(
    `document.querySelector('.ios-modal-panel input[placeholder="请输入 2-10 位姓名"]')?.value === ${JSON.stringify(EMP_NAME)}`,
    8000,
    '编辑员工弹窗回显'
  )
  check(
    '编辑员工：IosModal 回显成功',
    empEditModal.title.includes('编辑员工') &&
      empEditModal.width === '720px' &&
      empEditModal.role === 'dialog' &&
      empEditModal.close &&
      empEditModal.actions.includes('保存修改') &&
      !empEditModal.legacy,
    JSON.stringify({ title: empEditModal.title, width: empEditModal.width })
  )
  await setInput('input[placeholder="请输入 2-10 位姓名"]', EMP_NAME_EDIT)
  await clickButton('保存修改')
  await waitIosModalClosed('编辑员工弹窗关闭')
  const updated = await waitApi(
    `/emps?name=${encodeURIComponent(EMP_NAME_EDIT)}&page=1&pageSize=10`,
    (response) => response.code === 1 && response.data?.rows?.[0]?.name === EMP_NAME_EDIT,
    10000,
    '编辑员工生效'
  )
  check('编辑员工：后端已更新姓名', updated.code === 1 && updated.data?.rows?.[0]?.name === EMP_NAME_EDIT)

  /* ---------- 员工：删除 ---------- */
  await waitFor(`document.body.innerText.includes(${JSON.stringify(EMP_NAME_EDIT)})`, 8000, '编辑后列表刷新')
  await evaluate(rowButton(EMP_NAME_EDIT, '删除'))
  const empDeleteConfirm = await confirmInModal('确认删除')
  const deleted = await waitApi(
    `/emps?name=${encodeURIComponent(EMP_NAME_EDIT)}&page=1&pageSize=10`,
    (response) => response.code === 1 && response.data?.total === 0,
    10000,
    '删除员工生效'
  )
  const empRowGone = await waitForSoft(`!document.body.innerText.includes(${JSON.stringify(EMP_NAME_EDIT)})`, 6000)
  check(
    '删除员工：统一确认弹窗（420 居中、danger 按钮）且后端已删除、列表刷新',
    deleted.code === 1 &&
      deleted.data?.total === 0 &&
      empRowGone &&
      empDeleteConfirm.title === '删除员工' &&
      empDeleteConfirm.width === '420px' &&
      empDeleteConfirm.role === 'dialog' &&
      empDeleteConfirm.dangerButton &&
      !empDeleteConfirm.primaryButton &&
      JSON.stringify(empDeleteConfirm.buttons) === JSON.stringify(['取消', '确认删除']) &&
      !empDeleteConfirm.legacyMessageBox,
    JSON.stringify({ confirm: empDeleteConfirm, rowGone: empRowGone })
  )

  /* ---------- 部门：新增 ---------- */
  await goto('/departments?action=create')
  await waitIosModal('新增部门')
  const deptModal = await evaluate(readIosModal)
  await setInput('.ios-modal-panel input[placeholder="请输入部门名称，如：教研部"]', DEPT_NAME)
  await clickButton('创建部门')
  await waitIosModalClosed('新增部门弹窗关闭')
  const deptCreatedShown = await waitForSoft(`document.body.innerText.includes(${JSON.stringify(DEPT_NAME)})`, 8000)
  check(
    '新增部门：IosModal（680 居中）提交后关闭并出现部门卡片',
    deptCreatedShown &&
      deptModal?.title.includes('新增部门') &&
      deptModal.width === '680px' &&
      deptModal.role === 'dialog' &&
      deptModal.header &&
      deptModal.body &&
      deptModal.footer &&
      deptModal.close &&
      JSON.stringify(deptModal.actions) === JSON.stringify(['取消', '创建部门']) &&
      !deptModal.legacy,
    JSON.stringify({ title: deptModal?.title, width: deptModal?.width, shown: deptCreatedShown })
  )

  /* ---------- 部门：编辑 ---------- */
  const deptEditOpened = await evaluate(`(() => {
    const card = [...document.querySelectorAll('.dept-card')].find((el) => (el.innerText || '').includes(${JSON.stringify(DEPT_NAME)}));
    const button = card && [...card.querySelectorAll('button')].find((el) => (el.textContent || '').trim() === '编辑');
    if (!button) return false;
    button.click();
    return true;
  })()`)
  if (!deptEditOpened) throw new Error('未找到部门卡片「编辑」按钮')
  await waitIosModal('编辑部门')
  await waitIosModalIdle()
  const deptEditModal = await evaluate(readIosModal)
  await waitFor(
    `document.querySelector('.ios-modal-panel input[placeholder="请输入部门名称，如：教研部"]')?.value === ${JSON.stringify(DEPT_NAME)}`,
    8000,
    '编辑部门弹窗回显'
  )
  await setInput('.ios-modal-panel input[placeholder="请输入部门名称，如：教研部"]', DEPT_NAME_EDIT)
  await clickButton('保存修改')
  await waitIosModalClosed('编辑部门弹窗关闭')
  const deptUpdatedShown = await waitForSoft(`document.body.innerText.includes(${JSON.stringify(DEPT_NAME_EDIT)})`, 8000)
  check(
    '编辑部门：IosModal（680 居中）回显、保存后卡片已更新',
    deptUpdatedShown &&
      deptEditModal.title.includes('编辑部门') &&
      deptEditModal.width === '680px' &&
      deptEditModal.actions.includes('保存修改') &&
      !deptEditModal.legacy,
    JSON.stringify({ title: deptEditModal.title, width: deptEditModal.width, shown: deptUpdatedShown })
  )

  /* ---------- 部门：删除 ---------- */
  await evaluate(`(() => {
    const card = [...document.querySelectorAll('.dept-card')].find((el) => (el.innerText || '').includes(${JSON.stringify(DEPT_NAME_EDIT)}));
    const button = card && [...card.querySelectorAll('button')].find((el) => (el.textContent || '').trim() === '删除');
    if (!button) return false;
    button.click();
    return true;
  })()`)
  const deptDeleteConfirm = await confirmInModal('确认删除')
  const depts = await waitApi(
    '/depts',
    (response) => response.code === 1 && !(response.data || []).some((item) => item.name === DEPT_NAME_EDIT || item.name === DEPT_NAME),
    10000,
    '删除部门生效'
  )
  const deptCardGone = await waitForSoft(`!document.body.innerText.includes(${JSON.stringify(DEPT_NAME_EDIT)})`, 6000)
  check(
    '删除部门：统一确认弹窗（420 居中、danger 按钮）且后端已删除、卡片消失',
    depts.code === 1 &&
      !depts.data.some((item) => item.name === DEPT_NAME_EDIT || item.name === DEPT_NAME) &&
      deptCardGone &&
      deptDeleteConfirm.title === '删除部门' &&
      deptDeleteConfirm.width === '420px' &&
      deptDeleteConfirm.dangerButton &&
      JSON.stringify(deptDeleteConfirm.buttons) === JSON.stringify(['取消', '确认删除']) &&
      !deptDeleteConfirm.legacyMessageBox,
    JSON.stringify({ confirm: deptDeleteConfirm, cardGone: deptCardGone })
  )

  /* ---------- 班级：新增（路由 ?action=create 直接打开居中弹窗） ---------- */
  await goto('/classes?action=create')
  await waitFor(`Boolean(document.querySelector('.classes-page'))`, 8000, '班级管理页')
  await waitIosModal('新增班级')
  const classModal = await evaluate(readIosModal)
  await setInput('input[placeholder="请输入 2-30 位班级名称"]', CLASS_NAME)
  await setInput('input[placeholder="请输入教室名称，如：101"]', '101')
  await chooseSelect('学科', 'Java')
  await chooseSelectFirst('班主任')
  await setInput('input[placeholder="请选择开班日期"]', CLASS_BEGIN)
  await setInput('input[placeholder="请选择结课日期"]', CLASS_END)
  await clickButton('创建班级')
  await waitIosModalClosed('新增班级弹窗关闭')
  const classCreatedShown = await waitForSoft(`document.body.innerText.includes(${JSON.stringify(CLASS_NAME)})`, 8000)
  check(
    '新增班级：IosModal（720 居中）提交后关闭并出现新班级',
    classCreatedShown &&
      classModal?.title.includes('新增班级') &&
      classModal.width === '720px' &&
      classModal.role === 'dialog' &&
      classModal.header &&
      classModal.body &&
      classModal.footer &&
      classModal.close &&
      JSON.stringify(classModal.actions) === JSON.stringify(['取消', '创建班级']) &&
      !classModal.legacy,
    JSON.stringify({ title: classModal?.title, width: classModal?.width, shown: classCreatedShown })
  )

  const classList = await waitApi(
    `/clazzs?name=${encodeURIComponent(CLASS_NAME)}&page=1&pageSize=10`,
    (response) => response.code === 1 && response.data?.rows?.[0]?.name === CLASS_NAME,
    8000,
    '新增班级写入后端'
  )
  const createdClass = classList.data?.rows?.[0]
  const classId = createdClass?.id ?? null
  check(
    '新增班级：后端已保存学科/班主任/状态',
    classList.code === 1 &&
      createdClass?.name === CLASS_NAME &&
      createdClass?.subject === 1 &&
      createdClass?.status === '未开班' &&
      Boolean(createdClass?.masterName),
    `id=${classId} status=${createdClass?.status} master=${createdClass?.masterName}`
  )

  /* ---------- 班级：按名称筛选 ---------- */
  await setInput('#class-name-filter', CLASS_NAME)
  await evaluate(`(() => {
    const el = document.querySelector('#class-name-filter');
    el.dispatchEvent(new KeyboardEvent('keyup', { key: 'Enter', bubbles: true }));
  })()`)
  let classFilteredRows = 0
  for (let i = 0; i < 30; i += 1) {
    classFilteredRows = await evaluate(
      `[...document.querySelectorAll('.class-table .el-table__row')].filter((r) => r.offsetParent !== null).length`
    )
    if (classFilteredRows === 1) break
    await sleep(200)
  }
  check('班级按名称筛选：仅剩 1 条结果', classFilteredRows === 1, `实际 ${classFilteredRows} 条`)
  await clickButton('重置')
  await sleep(700)

  /* ---------- 班级：编辑 ---------- */
  await waitFor(`document.body.innerText.includes(${JSON.stringify(CLASS_NAME)})`, 8000, '新班级出现在列表')
  await evaluate(rowButton(CLASS_NAME, '编辑'))
  await waitIosModal('编辑班级')
  await waitIosModalIdle()
  const classEditModal = await evaluate(readIosModal)
  await waitFor(
    `document.querySelector('.ios-modal-panel input[placeholder="请输入 2-30 位班级名称"]')?.value === ${JSON.stringify(CLASS_NAME)}`,
    8000,
    '编辑班级弹窗回显'
  )
  check(
    '编辑班级：IosModal 回显成功',
    classEditModal.title.includes('编辑班级') &&
      classEditModal.width === '720px' &&
      classEditModal.role === 'dialog' &&
      classEditModal.close &&
      classEditModal.actions.includes('保存修改') &&
      !classEditModal.legacy,
    JSON.stringify({ title: classEditModal.title, width: classEditModal.width })
  )
  await setInput('input[placeholder="请输入 2-30 位班级名称"]', CLASS_NAME_EDIT)
  await setInput('input[placeholder="请输入教室名称，如：101"]', '102')
  await clickButton('保存修改')
  await waitIosModalClosed('编辑班级弹窗关闭')
  const updatedClassList = await waitApi(
    `/clazzs?name=${encodeURIComponent(CLASS_NAME_EDIT)}&page=1&pageSize=10`,
    (response) => response.code === 1 && response.data?.rows?.[0]?.name === CLASS_NAME_EDIT,
    10000,
    '编辑班级生效'
  )
  const updatedClass = updatedClassList.data?.rows?.[0]
  check(
    '编辑班级：后端已更新名称与教室',
    updatedClassList.code === 1 &&
      updatedClass?.id === classId &&
      updatedClass?.name === CLASS_NAME_EDIT &&
      updatedClass?.room === '102' &&
      updatedClass?.subject === 1,
    `id=${updatedClass?.id} room=${updatedClass?.room}`
  )

  /* ---------- 学员：新增（路由 ?action=create 直接打开居中弹窗） ---------- */
  await goto('/students?action=create')
  await waitFor(`Boolean(document.querySelector('.students-page'))`, 8000, '学员管理页')
  await waitIosModal('新增学员')
  const studentModal = await evaluate(readIosModal)
  await setInput('input[placeholder="请输入 2-20 位学员姓名"]', STUDENT_NAME)
  await setInput('input[placeholder="请输入 2-20 位学号"]', STUDENT_NO)
  await chooseRadio('性别', '女')
  await setInput('input[placeholder="请输入 11 位手机号"]', STUDENT_PHONE)
  await chooseSelect('学历', '本科')
  await chooseSelect('所属班级', CLASS_NAME_EDIT)
  await setInput('input[placeholder="请输入 15 或 18 位身份证号"]', STUDENT_ID_CARD)
  await chooseRadio('是否毕业', '是')
  await setInput('textarea[placeholder="请输入住址（不超过 100 字）"]', STUDENT_ADDRESS)
  await clickButton('创建学员')
  await waitIosModalClosed('新增学员弹窗关闭')
  const studentCreatedShown = await waitForSoft(`document.body.innerText.includes(${JSON.stringify(STUDENT_NAME)})`, 8000)
  check(
    '新增学员：IosModal（720 居中）提交后关闭并出现新学员',
    studentCreatedShown &&
      studentModal?.title.includes('新增学员') &&
      studentModal.width === '720px' &&
      studentModal.role === 'dialog' &&
      studentModal.header &&
      studentModal.body &&
      studentModal.footer &&
      studentModal.close &&
      JSON.stringify(studentModal.actions) === JSON.stringify(['取消', '创建学员']) &&
      !studentModal.legacy,
    JSON.stringify({ title: studentModal?.title, width: studentModal?.width, shown: studentCreatedShown })
  )

  const studentList = await waitApi(
    `/students?name=${encodeURIComponent(STUDENT_NAME)}&page=1&pageSize=10`,
    (response) => response.code === 1 && response.data?.rows?.[0]?.name === STUDENT_NAME,
    8000,
    '新增学员写入后端'
  )
  const createdStudent = studentList.data?.rows?.[0]
  check(
    '新增学员：后端已保存性别/学历/班级/身份证',
    studentList.code === 1 &&
      createdStudent?.name === STUDENT_NAME &&
      createdStudent?.no === STUDENT_NO &&
      createdStudent?.gender === 2 &&
      createdStudent?.degree === 4 &&
      createdStudent?.isCollege === 1 &&
      createdStudent?.clazzId === classId &&
      createdStudent?.clazzName === CLASS_NAME_EDIT,
    `id=${createdStudent?.id} clazz=${createdStudent?.clazzName} degree=${createdStudent?.degree}`
  )

  /* ---------- 学员：编辑 ---------- */
  await waitFor(`document.body.innerText.includes(${JSON.stringify(STUDENT_NAME)})`, 8000, '新学员出现在列表')
  await evaluate(rowButton(STUDENT_NAME, '编辑'))
  await waitIosModal('编辑学员')
  await waitIosModalIdle()
  const studentEditModal = await evaluate(readIosModal)
  await waitFor(
    `document.querySelector('.ios-modal-panel input[placeholder="请输入 2-20 位学员姓名"]')?.value === ${JSON.stringify(STUDENT_NAME)}`,
    8000,
    '编辑学员弹窗回显'
  )
  check(
    '编辑学员：IosModal 回显成功',
    studentEditModal.title.includes('编辑学员') &&
      studentEditModal.width === '720px' &&
      studentEditModal.role === 'dialog' &&
      studentEditModal.close &&
      studentEditModal.actions.includes('保存修改') &&
      !studentEditModal.legacy,
    JSON.stringify({ title: studentEditModal.title, width: studentEditModal.width })
  )
  await setInput('input[placeholder="请输入 2-20 位学员姓名"]', STUDENT_NAME_EDIT)
  await clickButton('保存修改')
  await waitIosModalClosed('编辑学员弹窗关闭')
  const updatedStudentList = await waitApi(
    `/students?name=${encodeURIComponent(STUDENT_NAME_EDIT)}&page=1&pageSize=10`,
    (response) => response.code === 1 && response.data?.rows?.[0]?.name === STUDENT_NAME_EDIT,
    10000,
    '编辑学员生效'
  )
  const updatedStudent = updatedStudentList.data?.rows?.[0]
  check(
    '编辑学员：后端已更新姓名并保留班级/学历/毕业信息',
    updatedStudentList.code === 1 &&
      updatedStudent?.id === createdStudent?.id &&
      updatedStudent?.name === STUDENT_NAME_EDIT &&
      updatedStudent?.clazzId === classId &&
      updatedStudent?.degree === 4 &&
      updatedStudent?.gender === 2 &&
      updatedStudent?.isCollege === 1 &&
      updatedStudent?.violationCount === 0,
    `id=${updatedStudent?.id} clazz=${updatedStudent?.clazzId} isCollege=${updatedStudent?.isCollege}`
  )

  /* ---------- 学员：违纪处理（score 正整数） ---------- */
  await waitFor(`document.body.innerText.includes(${JSON.stringify(STUDENT_NAME_EDIT)})`, 8000, '编辑后学员列表刷新')
  await evaluate(rowButton(STUDENT_NAME_EDIT, '违纪处理'))
  await waitIosModal('违纪处理')
  const violationModal = await evaluate(readIosModal)
  await waitFor(`document.querySelector('.violation-score input') !== null`, 5000, '违纪扣分输入框')
  await sleep(250)
  await setInput('.violation-score input', '3')
  await clickButton('确认处理')
  await waitIosModalClosed('违纪处理弹窗关闭')
  const violatedList = await waitApi(
    `/students?name=${encodeURIComponent(STUDENT_NAME_EDIT)}&page=1&pageSize=10`,
    (response) => {
      const row = response.data?.rows?.[0]
      return response.code === 1 && row?.violationCount === 1 && row?.violationScore === 3
    },
    10000,
    '违纪处理生效'
  )
  const violatedStudent = violatedList.data?.rows?.[0]
  check(
    '违纪处理：IosModal（680 居中）提交后违纪次数 +1、累计扣分 +3',
    violatedList.code === 1 &&
      violatedStudent?.violationCount === 1 &&
      violatedStudent?.violationScore === 3 &&
      violationModal?.title.includes('违纪处理') &&
      violationModal.width === '680px' &&
      violationModal.role === 'dialog' &&
      violationModal.header &&
      violationModal.body &&
      violationModal.footer &&
      violationModal.actions.includes('确认处理') &&
      !violationModal.legacy,
    `count=${violatedStudent?.violationCount} score=${violatedStudent?.violationScore} modal=${violationModal?.width}`
  )

  /* ---------- 班级：存在学员时删除被后端拒绝（由请求层提示） ---------- */
  await goto('/classes')
  await waitFor(`document.body.innerText.includes(${JSON.stringify(CLASS_NAME_EDIT)})`, 8000, '班级列表')
  await evaluate(rowButton(CLASS_NAME_EDIT, '删除'))
  const rejectConfirm = await confirmInModal('确认删除')
  const rejectShown = await waitForSoft(
    `document.body.innerText.includes('该班级下存在学员，无法删除')`,
    8000
  )
  check(
    '删除班级：存在学员时后端拒绝并提示「该班级下存在学员，无法删除」',
    rejectShown &&
      rejectConfirm.title === '删除班级' &&
      rejectConfirm.width === '420px' &&
      rejectConfirm.dangerButton &&
      !rejectConfirm.legacyMessageBox,
    JSON.stringify({ rejectShown, confirm: rejectConfirm })
  )
  const afterReject = await api(`/clazzs?name=${encodeURIComponent(CLASS_NAME_EDIT)}&page=1&pageSize=10`)
  check(
    '删除班级：被拒绝后班级仍然存在',
    afterReject.code === 1 && afterReject.data?.rows?.[0]?.id === classId
  )

  /* ---------- 学员：删除（先删学员，班级才能删除） ---------- */
  await goto('/students')
  await waitFor(`document.body.innerText.includes(${JSON.stringify(STUDENT_NAME_EDIT)})`, 8000, '学员列表')
  await evaluate(rowButton(STUDENT_NAME_EDIT, '删除'))
  const studentDeleteConfirm = await confirmInModal('确认删除')
  const deletedStudent = await waitApi(
    `/students?name=${encodeURIComponent(STUDENT_NAME_EDIT)}&page=1&pageSize=10`,
    (response) => response.code === 1 && response.data?.total === 0,
    10000,
    '删除学员生效'
  )
  const studentRowGone = await waitForSoft(`!document.body.innerText.includes(${JSON.stringify(STUDENT_NAME_EDIT)})`, 6000)
  check(
    '删除学员：统一确认弹窗（420 居中、danger 按钮）且后端已删除、列表刷新',
    deletedStudent.code === 1 &&
      deletedStudent.data?.total === 0 &&
      studentRowGone &&
      studentDeleteConfirm.title === '删除学员' &&
      studentDeleteConfirm.width === '420px' &&
      studentDeleteConfirm.dangerButton &&
      JSON.stringify(studentDeleteConfirm.buttons) === JSON.stringify(['取消', '确认删除']) &&
      !studentDeleteConfirm.legacyMessageBox,
    JSON.stringify({ confirm: studentDeleteConfirm, rowGone: studentRowGone })
  )

  /* ---------- 班级：删除 ---------- */
  await goto('/classes')
  await waitFor(`document.body.innerText.includes(${JSON.stringify(CLASS_NAME_EDIT)})`, 8000, '班级列表')
  await evaluate(rowButton(CLASS_NAME_EDIT, '删除'))
  const classDeleteConfirm = await confirmInModal('确认删除')
  const deletedClass = await waitApi(
    `/clazzs?name=${encodeURIComponent(CLASS_NAME_EDIT)}&page=1&pageSize=10`,
    (response) => response.code === 1 && response.data?.total === 0,
    10000,
    '删除班级生效'
  )
  const classRowGone = await waitForSoft(`!document.body.innerText.includes(${JSON.stringify(CLASS_NAME_EDIT)})`, 6000)
  check(
    '删除班级：统一确认弹窗（420 居中、danger 按钮）且后端已删除、列表刷新',
    deletedClass.code === 1 &&
      deletedClass.data?.total === 0 &&
      classRowGone &&
      classDeleteConfirm.title === '删除班级' &&
      classDeleteConfirm.width === '420px' &&
      classDeleteConfirm.dangerButton &&
      JSON.stringify(classDeleteConfirm.buttons) === JSON.stringify(['取消', '确认删除']) &&
      !classDeleteConfirm.legacyMessageBox,
    JSON.stringify({ confirm: classDeleteConfirm, rowGone: classRowGone })
  )

  /* ---------- 数据统计页：员工信息统计 / 学员信息统计两个分类 ---------- */
  await goto('/reports')
  await waitFor(`Boolean(document.querySelector('.reports-page'))`, 8000, '数据统计页')
  await waitFor(
    `(() => {
      const tabs = [...document.querySelectorAll('.report-tabs [role="tab"]')];
      const panels = [...document.querySelectorAll('.report-panel')];
      return (
        tabs.length === 2 &&
        tabs[0]?.getAttribute('aria-selected') === 'true' &&
        panels.length === 2 &&
        !document.querySelector('.report-skeleton') &&
        !document.querySelector('.report-panel .error-state')
      );
    })()`,
    12000,
    '默认员工信息统计加载完成'
  )
  await openReportsPopover()
  const employeePopover = await readReportsPopover()
  await closeReportsPopover()
  const employeeView = await evaluate(`(() => {
    const tabs = [...document.querySelectorAll('.report-tabs [role="tab"]')];
    const selected = tabs.find((el) => el.getAttribute('aria-selected') === 'true');
    const panel = (key) => document.querySelector('.report-panel[data-panel="' + key + '"]');
    return {
      selectedTab: selected?.getAttribute('data-tab') || '',
      tabLabels: tabs.map((el) => (el.textContent || '').trim()),
      panels: [...document.querySelectorAll('.report-panel')].map((el) => el.getAttribute('data-panel')),
      summary: [...document.querySelectorAll('[data-summary="employee"] .summary-label')].map((el) => (el.textContent || '').trim()),
      employeePanel: Boolean(document.querySelector('[data-tab-panel="employee"]')),
      studentPanel: Boolean(document.querySelector('[data-tab-panel="student"]')),
      dockActive: document.querySelector('nav.dock .dock-item.is-active')?.getAttribute('data-nav') || '',
      dockReportsActive: document.querySelector('.dock-item[data-nav="reports"]')?.classList.contains('is-active') || false,
      legacyNav: Boolean(document.querySelector('.sidebar, .nav-item, .nav-sub-item, .tab-bar, .menu-btn')),
      donut: Boolean(panel('gender')?.querySelector('.gender-donut')),
      jobRows: panel('job')?.querySelectorAll('.job-row').length || 0,
      url: location.pathname + location.search
    };
  })()`)
  check(
    '数据统计页默认「员工信息统计」：Dock 高亮 + Popover 子项联动 + 员工概览/环形图/条形图，无学员内容',
    employeeView.selectedTab === 'employee' &&
      employeeView.tabLabels.some((text) => text.includes('员工信息统计')) &&
      employeeView.tabLabels.some((text) => text.includes('学员信息统计')) &&
      employeeView.panels.length === 2 &&
      employeeView.panels.includes('gender') &&
      employeeView.panels.includes('job') &&
      employeeView.employeePanel &&
      !employeeView.studentPanel &&
      employeeView.dockActive === 'reports' &&
      employeeView.dockReportsActive &&
      !employeeView.legacyNav &&
      employeePopover.open &&
      employeePopover.role === 'menu' &&
      JSON.stringify(employeePopover.tabs) === JSON.stringify(['employee', 'student']) &&
      employeePopover.labels[0]?.includes('员工信息统计') &&
      employeePopover.labels[1]?.includes('学员信息统计') &&
      JSON.stringify(employeePopover.active) === JSON.stringify(['employee']) &&
      employeePopover.reportsDockActive &&
      employeePopover.reportsDockExpanded &&
      employeeView.donut &&
      employeeView.jobRows === 6 &&
      ['员工总数', '男性员工', '女性员工', '有数据职位类别'].every((label) => employeeView.summary.includes(label)),
    JSON.stringify({ selected: employeeView.selectedTab, panels: employeeView.panels, summary: employeeView.summary, dock: employeeView.dockActive, popover: employeePopover, url: employeeView.url })
  )

  /* ---------- 数据统计页：点击顶部 Tab 切换「学员信息统计」 ---------- */
  const clickedStudentTab = await evaluate(`(() => {
    const button = document.querySelector('.report-tabs [role="tab"][data-tab="student"]');
    if (!button) return false;
    button.click();
    return true;
  })()`)
  if (!clickedStudentTab) throw new Error('未找到「学员信息统计」Tab 按钮')
  await waitFor(
    `location.search.includes('tab=student') && Boolean(document.querySelector('[data-tab-panel="student"]'))`,
    8000,
    '切换到学员信息统计并同步 URL'
  )
  await waitFor(
    `(() => {
      const panels = [...document.querySelectorAll('.report-panel')];
      return (
        panels.length === 2 &&
        !document.querySelector('.report-skeleton') &&
        !document.querySelector('.report-panel .error-state')
      );
    })()`,
    12000,
    '学员信息统计图表加载完成'
  )
  await openReportsPopover()
  const studentPopover = await readReportsPopover()
  await closeReportsPopover()
  const studentView = await evaluate(`(() => {
    const panel = (key) => document.querySelector('.report-panel[data-panel="' + key + '"]');
    return {
      selectedTab: document.querySelector('.report-tabs [role="tab"][aria-selected="true"]')?.getAttribute('data-tab') || '',
      panels: [...document.querySelectorAll('.report-panel')].map((el) => el.getAttribute('data-panel')),
      summary: [...document.querySelectorAll('[data-summary="student"] .summary-label')].map((el) => (el.textContent || '').trim()),
      employeePanel: Boolean(document.querySelector('[data-tab-panel="employee"]')),
      studentPanel: Boolean(document.querySelector('[data-tab-panel="student"]')),
      dockActive: document.querySelector('nav.dock .dock-item.is-active')?.getAttribute('data-nav') || '',
      dockReportsActive: document.querySelector('.dock-item[data-nav="reports"]')?.classList.contains('is-active') || false,
      degreeChart: Boolean(panel('degree')?.querySelector('.bar-chart svg')),
      clazzChart: Boolean(panel('clazz')?.querySelector('.bar-chart svg')),
      url: location.pathname + location.search
    };
  })()`)
  check(
    '数据统计页通过顶部 Tab 切换「学员信息统计」：URL 同步 ?tab=student、Dock Popover 子项联动、仅展示学员内容',
    studentView.selectedTab === 'student' &&
      studentView.panels.length === 2 &&
      studentView.panels.includes('degree') &&
      studentView.panels.includes('clazz') &&
      studentView.studentPanel &&
      !studentView.employeePanel &&
      studentView.dockActive === 'reports' &&
      studentView.dockReportsActive &&
      JSON.stringify(studentPopover.active) === JSON.stringify(['student']) &&
      studentPopover.reportsDockActive &&
      studentPopover.reportsDockExpanded &&
      studentView.degreeChart &&
      studentView.clazzChart &&
      ['学员总数', '班级数量', '有学员的班级', '班级总人数'].every((label) => studentView.summary.includes(label)),
    JSON.stringify({ selected: studentView.selectedTab, panels: studentView.panels, summary: studentView.summary, dock: studentView.dockActive, popoverActive: studentPopover.active, url: studentView.url })
  )

  /* ---------- 数据统计页：浏览器后退 / 前进（Dock Popover 子项同步） ---------- */
  await evaluate('history.back()')
  await waitFor(
    `Boolean(document.querySelector('[data-tab-panel="employee"]')) && !document.querySelector('[data-tab-panel="student"]')`,
    8000,
    '浏览器后退回到员工信息统计'
  )
  await openReportsPopover()
  const backPopover = await readReportsPopover()
  await closeReportsPopover()
  const reportBack = await evaluate(`({
    selectedTab: document.querySelector('.report-tabs [role="tab"][aria-selected="true"]')?.getAttribute('data-tab') || '',
    donut: Boolean(document.querySelector('.report-panel[data-panel="gender"] .gender-donut')),
    jobRows: document.querySelectorAll('.report-panel[data-panel="job"] .job-row').length,
    dockActive: document.querySelector('nav.dock .dock-item.is-active')?.getAttribute('data-nav') || '',
    url: location.pathname + location.search
  })`)
  check(
    '数据统计页：浏览器后退回到「员工信息统计」，Dock Popover 当前子项同步',
    reportBack.selectedTab === 'employee' &&
      reportBack.donut &&
      reportBack.jobRows === 6 &&
      reportBack.dockActive === 'reports' &&
      !reportBack.url.includes('tab=student') &&
      JSON.stringify(backPopover.active) === JSON.stringify(['employee']) &&
      backPopover.reportsDockActive,
    JSON.stringify({ ...reportBack, popoverActive: backPopover.active })
  )

  await evaluate('history.forward()')
  await waitFor(
    `Boolean(document.querySelector('[data-tab-panel="student"]')) && !document.querySelector('[data-tab-panel="employee"]') && location.search.includes('tab=student')`,
    8000,
    '浏览器前进回学员信息统计'
  )
  await openReportsPopover()
  const forwardPopover = await readReportsPopover()
  await closeReportsPopover()
  const reportForward = await evaluate(`({
    selectedTab: document.querySelector('.report-tabs [role="tab"][aria-selected="true"]')?.getAttribute('data-tab') || '',
    degreeChart: Boolean(document.querySelector('.report-panel[data-panel="degree"] .bar-chart svg')),
    clazzChart: Boolean(document.querySelector('.report-panel[data-panel="clazz"] .bar-chart svg')),
    dockActive: document.querySelector('nav.dock .dock-item.is-active')?.getAttribute('data-nav') || ''
  })`)
  check(
    '数据统计页：浏览器前进回到「学员信息统计」，Dock Popover 当前子项同步',
    reportForward.selectedTab === 'student' &&
      reportForward.degreeChart &&
      reportForward.clazzChart &&
      reportForward.dockActive === 'reports' &&
      JSON.stringify(forwardPopover.active) === JSON.stringify(['student']) &&
      forwardPopover.reportsDockActive,
    JSON.stringify({ ...reportForward, popoverActive: forwardPopover.active })
  )

  /* ---------- 数据统计页：?tab=student 深链直达 ---------- */
  await goto('/reports?tab=student')
  await waitFor(`Boolean(document.querySelector('.reports-page'))`, 8000, '数据统计页（深链）')
  await waitFor(
    `(() => {
      const selected = document.querySelector('.report-tabs [role="tab"][aria-selected="true"]');
      return (
        selected?.getAttribute('data-tab') === 'student' &&
        Boolean(document.querySelector('[data-tab-panel="student"]')) &&
        !document.querySelector('[data-tab-panel="employee"]') &&
        document.querySelectorAll('.report-panel').length === 2 &&
        !document.querySelector('.report-skeleton') &&
        !document.querySelector('.report-panel .error-state')
      );
    })()`,
    12000,
    '?tab=student 深链加载学员信息统计'
  )
  await openReportsPopover()
  const deepLinkPopover = await readReportsPopover()
  await closeReportsPopover()
  const reportDeepLink = await evaluate(`({
    selectedTab: document.querySelector('.report-tabs [role="tab"][aria-selected="true"]')?.getAttribute('data-tab') || '',
    panels: [...document.querySelectorAll('.report-panel')].map((el) => el.getAttribute('data-panel')),
    degreeChart: Boolean(document.querySelector('.report-panel[data-panel="degree"] .bar-chart svg')),
    clazzChart: Boolean(document.querySelector('.report-panel[data-panel="clazz"] .bar-chart svg')),
    dockActive: document.querySelector('nav.dock .dock-item.is-active')?.getAttribute('data-nav') || '',
    dockReportsActive: document.querySelector('.dock-item[data-nav="reports"]')?.classList.contains('is-active') || false,
    url: location.pathname + location.search
  })`)
  check(
    '数据统计页：?tab=student 深链直达「学员信息统计」，Dock Popover 当前子项正确',
    reportDeepLink.selectedTab === 'student' &&
      reportDeepLink.panels.length === 2 &&
      reportDeepLink.panels.includes('degree') &&
      reportDeepLink.panels.includes('clazz') &&
      reportDeepLink.degreeChart &&
      reportDeepLink.clazzChart &&
      reportDeepLink.dockActive === 'reports' &&
      reportDeepLink.dockReportsActive &&
      JSON.stringify(deepLinkPopover.active) === JSON.stringify(['student']) &&
      deepLinkPopover.reportsDockActive &&
      deepLinkPopover.reportsDockExpanded,
    JSON.stringify({ ...reportDeepLink, popoverActive: deepLinkPopover.active })
  )

  /* ---------- 数据统计页：通过 Dock Popover 切回员工 Tab + 刷新按钮 ---------- */
  await openReportsPopover()
  const clickedEmployeeItem = await evaluate(`(() => {
    const item = document.querySelector('.dock-popover-item[data-tab="employee"]');
    if (!item) return false;
    item.click();
    return true;
  })()`)
  if (!clickedEmployeeItem) throw new Error('未找到 Popover「员工信息统计」子项')
  await waitFor(
    `location.search.includes('tab=employee') && Boolean(document.querySelector('[data-tab-panel="employee"]'))`,
    8000,
    'Popover 切回员工信息统计并同步 URL'
  )
  await waitFor(`!document.querySelector('.dock-popover')`, 5000, 'Popover 自动收起')
  await waitFor(
    `document.querySelectorAll('.report-panel').length === 2 && !document.querySelector('.report-skeleton') && !document.querySelector('.report-panel .error-state')`,
    12000,
    '员工信息统计重新加载完成'
  )
  const reportBackToEmployee = await evaluate(`({
    selectedTab: document.querySelector('.report-tabs [role="tab"][aria-selected="true"]')?.getAttribute('data-tab') || '',
    panels: [...document.querySelectorAll('.report-panel')].map((el) => el.getAttribute('data-panel')),
    url: location.pathname + location.search,
    dockActive: document.querySelector('nav.dock .dock-item.is-active')?.getAttribute('data-nav') || '',
    popoverOpen: Boolean(document.querySelector('.dock-popover'))
  })`)
  check(
    '数据统计页：通过 Dock Popover 切回「员工信息统计」，URL 同步 ?tab=employee 且 Popover 自动收起',
    reportBackToEmployee.selectedTab === 'employee' &&
      reportBackToEmployee.panels.length === 2 &&
      reportBackToEmployee.panels.includes('gender') &&
      reportBackToEmployee.panels.includes('job') &&
      reportBackToEmployee.url.includes('tab=employee') &&
      reportBackToEmployee.dockActive === 'reports' &&
      !reportBackToEmployee.popoverOpen,
    JSON.stringify(reportBackToEmployee)
  )

  await clickButton('刷新数据')
  await waitFor(
    `(() => {
      const button = [...document.querySelectorAll('.page-actions button')].find((el) => (el.textContent || '').includes('刷新数据'));
      return Boolean(button) && !button.classList.contains('is-loading') && !document.querySelector('.report-skeleton');
    })()`,
    12000,
    '刷新数据完成'
  )
  const reportRefreshed = await evaluate(`({
    donut: Boolean(document.querySelector('.report-panel[data-panel="gender"] .gender-donut')),
    jobRows: document.querySelectorAll('.report-panel[data-panel="job"] .job-row').length,
    error: Boolean(document.querySelector('.report-panel .error-state'))
  })`)
  check(
    '数据统计页：刷新按钮重新拉取全部四块数据且无错误',
    reportRefreshed.donut && reportRefreshed.jobRows === 6 && !reportRefreshed.error,
    JSON.stringify(reportRefreshed)
  )

  /* ---------- 操作日志页 ---------- */
  await goto('/logs')
  await waitFor(`Boolean(document.querySelector('.logs-page'))`, 8000, '操作日志页')
  await waitFor(
    `(() => {
      const rows = [...document.querySelectorAll('.log-table .el-table__row')].filter((r) => r.offsetParent !== null);
      const masks = [...document.querySelectorAll('.log-table .el-loading-mask')];
      const loading = masks.some((el) => getComputedStyle(el).display !== 'none');
      return rows.length > 0 && !loading;
    })()`,
    12000,
    '操作日志加载完成'
  )
  const logView = await evaluate(`(() => {
    const rows = [...document.querySelectorAll('.log-table .el-table__row')].filter((r) => r.offsetParent !== null);
    const first = rows[0]?.innerText || '';
    return {
      count: rows.length,
      hasCost: rows.some((r) => /\\d+\\s*ms/.test(r.innerText || '')),
      firstText: first,
      bodyText: document.body.innerText
    };
  })()`)
  const logPage = await api('/log/page?page=1&pageSize=10')
  const logRows = logPage.data?.rows || []
  const operatorNames = [...new Set(logRows.map((row) => row.operateEmpName).filter(Boolean))]
  check(
    '操作日志页：展示操作人、时间、类名.方法名、参数/返回值与耗时',
    logPage.code === 1 &&
      (logPage.data?.total ?? 0) > 0 &&
      logView.count > 0 &&
      logView.hasCost &&
      logView.firstText.includes('.') &&
      logView.bodyText.includes('Result') &&
      operatorNames.length > 0 &&
      operatorNames.every((name) => logView.bodyText.includes(name)),
    `rows=${logView.count} total=${logPage.data?.total}`
  )
  const recentLogs = (await api('/log/page?page=1&pageSize=50')).data?.rows || []
  check(
    '操作日志：包含本次冒烟写操作记录',
    recentLogs.some((row) => `${row.methodParams || ''}${row.returnValue || ''}`.includes('冒烟'))
  )

  // 详情弹窗：展开查看完整参数与返回值（760 居中 IosModal，关闭用 Footer 的「关闭」按钮）
  await evaluate(rowButton('', '详情'))
  await waitFor(`Boolean(document.querySelector('.ios-modal-panel[data-ios-modal] .log-detail'))`, 8000, '日志详情弹窗')
  const logModal = await evaluate(readIosModal)
  const logDetailText = await evaluate(`document.querySelector('.log-detail')?.innerText || ''`)
  check(
    '操作日志：详情弹窗（760 居中 IosModal）展示完整参数与返回值',
    logModal.title.includes('操作日志详情') &&
      logModal.width === '760px' &&
      logModal.role === 'dialog' &&
      logModal.header &&
      logModal.body &&
      logModal.footer &&
      logModal.close &&
      JSON.stringify(logModal.actions) === JSON.stringify(['关闭']) &&
      !logModal.legacy &&
      logDetailText.includes('操作参数') &&
      logDetailText.includes('返回值') &&
      logDetailText.includes('类名.方法名') &&
      logDetailText.includes('ms') &&
      logDetailText.length > 40,
    JSON.stringify({ title: logModal.title, width: logModal.width, actions: logModal.actions })
  )
  await clickButton('关闭', "document.querySelector('.ios-modal-panel .ios-modal-actions')")
  await waitIosModalClosed('日志详情弹窗关闭')

  /* ---------- 退出登录 ---------- */
  await evaluate(`document.querySelector('.user-chip')?.click()`)
  const findLogoutItem = `[...document.querySelectorAll('.el-dropdown-menu__item')].find((el) => (el.innerText || '').includes('退出登录') && el.getClientRects().length > 0)`
  await waitFor(`Boolean(${findLogoutItem})`, 5000, '账号下拉菜单')
  await evaluate(`(() => { const item = ${findLogoutItem}; if (!item) return false; item.click(); return true; })()`)
  const logoutConfirm = await confirmInModal('退出登录')
  await waitFor(`location.pathname === '/login'`, 10000, '退出后跳转登录页')
  const loggedOut = await evaluate(`!localStorage.getItem('zxyf_auth')`)
  check(
    '退出登录：统一确认弹窗（420 居中、primary 蓝色）→ 清除本地登录态并返回登录页',
    logoutConfirm.title === '退出登录' &&
      logoutConfirm.width === '420px' &&
      logoutConfirm.role === 'dialog' &&
      logoutConfirm.primaryButton &&
      !logoutConfirm.dangerButton &&
      JSON.stringify(logoutConfirm.buttons) === JSON.stringify(['取消', '退出登录']) &&
      !logoutConfirm.legacyMessageBox &&
      loggedOut,
    JSON.stringify({ ...logoutConfirm, loggedOut })
  )
}

main()
  .catch((error) => {
    console.error(`\n冒烟测试中断: ${error.message}`)
    results.push({ name: '脚本中断', ok: false })
  })
  .finally(async () => {
    // 结束时兜底清理（成功路径已随流程删除；中断时避免残留「冒烟」测试数据）
    if (apiToken) {
      try {
        await cleanupTestData()
      } catch (error) {
        console.error(`清理测试数据失败: ${error.message}`)
      }
    }
    const failed = results.filter((item) => !item.ok).length
    console.log(`\n共 ${results.length} 项检查，失败 ${failed} 项`)
    try {
      await send('Browser.close')
    } catch {
      // 忽略关闭错误
    }
    try {
      ws?.close()
    } catch {
      // 忽略
    }
    edge.kill()
    process.exitCode = failed ? 1 : 0
  })
