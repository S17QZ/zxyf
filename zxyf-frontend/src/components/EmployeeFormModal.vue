<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Delete, InfoFilled, Plus } from '@element-plus/icons-vue'

import { createEmployee, fetchEmployee, updateEmployee } from '@/api/emp'
import { uploadImage } from '@/api/upload'
import { GENDER_OPTIONS, JOB_OPTIONS } from '@/constants'
import EmployeeAvatar from './EmployeeAvatar.vue'
import IosModal from './IosModal.vue'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  employeeId: { type: [Number, String], default: null },
  departments: { type: Array, default: () => [] }
})

const emit = defineEmits(['update:modelValue', 'saved'])

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

const isEdit = computed(
  () => props.employeeId !== null && props.employeeId !== undefined && props.employeeId !== ''
)
const modalTitle = computed(() => (isEdit.value ? '编辑员工' : '添加员工'))

/* ---------- 表单数据 ---------- */
const formRef = ref(null)
const loadingDetail = ref(false)
const saving = ref(false)
const uploading = ref(false)
const originalPosition = ref('')

function emptyForm() {
  return {
    username: '',
    name: '',
    gender: 1,
    phone: '',
    password: '',
    job: null,
    salary: null,
    entryDate: '',
    deptId: null,
    image: '',
    exprList: []
  }
}

const form = reactive(emptyForm())

function applyEmployee(data) {
  Object.assign(form, {
    username: data.username || '',
    name: data.name || '',
    gender: data.gender || 1,
    phone: data.phone || '',
    // 详情接口不返回密码，编辑时留空表示不修改
    password: '',
    job: data.job ?? null,
    salary: data.salary === null || data.salary === undefined ? null : Number(data.salary),
    entryDate: data.entryDate || '',
    deptId: data.deptId ?? null,
    image: data.image || '',
    exprList: (data.exprList || []).map((item) => ({
      begin: item.begin || '',
      end: item.end || '',
      company: item.company || '',
      job: item.job || ''
    }))
  })
  // 历史职位不在标准职位内时，后端只接受 job 编码，保存会清空原职位文本
  originalPosition.value = data.job ? '' : data.position || ''
}

async function initForm() {
  originalPosition.value = ''
  Object.assign(form, emptyForm())
  if (isEdit.value) {
    loadingDetail.value = true
    try {
      const data = await fetchEmployee(props.employeeId)
      applyEmployee(data)
    } catch {
      visible.value = false
      return
    } finally {
      loadingDetail.value = false
    }
  }
  await nextTick()
  formRef.value?.clearValidate()
}

watch(
  () => [props.modelValue, props.employeeId],
  ([open]) => {
    if (open) initForm()
  }
)

/* ---------- 校验规则 ---------- */
function validateSalary(rule, value, callback) {
  if (value === null || value === undefined || value === '') {
    callback()
    return
  }
  const number = Number(value)
  if (!Number.isFinite(number) || number < 0) {
    callback(new Error('薪资不能为负数'))
    return
  }
  if (!/^\d{1,8}(\.\d{1,2})?$/.test(String(number))) {
    callback(new Error('薪资最多 8 位整数、2 位小数'))
    return
  }
  callback()
}

function validateEnd(index) {
  return (rule, value, callback) => {
    const item = form.exprList[index]
    if (value && item?.begin && value < item.begin) {
      callback(new Error('结束日期不能早于开始日期'))
      return
    }
    callback()
  }
}

function validatePassword(rule, value, callback) {
  if (value === null || value === undefined || String(value).trim() === '') {
    callback()
    return
  }
  const length = String(value).length
  if (length < 6 || length > 20) {
    callback(new Error('密码长度必须为 6-20 位'))
    return
  }
  callback()
}

const rules = computed(() => {
  const result = {
    username: [
      { required: true, message: '请输入用户名', trigger: 'blur' },
      { min: 2, max: 20, message: '用户名长度必须为 2-20 位', trigger: 'blur' },
      { pattern: /^[A-Za-z]+$/, message: '用户名只能包含字母', trigger: 'blur' }
    ],
    name: [
      { required: true, message: '请输入姓名', trigger: 'blur' },
      { min: 2, max: 10, message: '姓名长度必须为 2-10 位', trigger: 'blur' }
    ],
    gender: [{ required: true, message: '请选择性别', trigger: 'change' }],
    phone: [
      { required: true, message: '请输入手机号', trigger: 'blur' },
      { pattern: /^1\d{10}$/, message: '请输入 11 位有效手机号', trigger: 'blur' }
    ],
    password: [{ validator: validatePassword, trigger: 'blur' }],
    salary: [{ validator: validateSalary, trigger: 'blur' }]
  }

  form.exprList.forEach((item, index) => {
    result[`exprList.${index}.begin`] = [
      { required: true, message: '请选择开始日期', trigger: 'change' }
    ]
    result[`exprList.${index}.end`] = [{ validator: validateEnd(index), trigger: 'change' }]
    result[`exprList.${index}.company`] = [
      { required: true, message: '请输入公司名称', trigger: 'blur' },
      { min: 2, max: 50, message: '公司名称长度必须为 2-50 位', trigger: 'blur' }
    ]
    result[`exprList.${index}.job`] = [
      { required: true, message: '请输入工作职位', trigger: 'blur' },
      { min: 2, max: 50, message: '工作职位长度必须为 2-50 位', trigger: 'blur' }
    ]
  })

  return result
})

/* ---------- 工作经历 ---------- */
function addExperience() {
  form.exprList.push({ begin: '', end: '', company: '', job: '' })
}

function removeExperience(index) {
  form.exprList.splice(index, 1)
  nextTick(() => formRef.value?.clearValidate())
}

function onBeginChange(index) {
  nextTick(() => {
    formRef.value?.validateField(`exprList.${index}.end`).catch(() => {})
  })
}

/* ---------- 头像上传 ---------- */
function beforeUpload(file) {
  const allowedType =
    ['image/png', 'image/jpeg'].includes(file.type) || /\.(png|jpe?g)$/i.test(file.name)
  if (!allowedType) {
    ElMessage.error('仅支持 PNG、JPG、JPEG 格式的图片')
    return false
  }
  if (file.size > 2 * 1024 * 1024) {
    ElMessage.error('图片大小不能超过 2MB')
    return false
  }
  return true
}

async function handleUpload(options) {
  uploading.value = true
  try {
    const url = await uploadImage(options.file)
    if (!url || typeof url !== 'string') {
      throw new Error('上传接口未返回图片地址')
    }
    // 上传成功后再确认图片地址真实可加载，避免“提示成功但头像不显示”的静默失败
    await preloadImage(url)
    form.image = url
    ElMessage.success('头像上传成功')
    options.onSuccess?.(url)
  } catch (error) {
    if (!error?.business && !error?.network) {
      ElMessage.error(error?.message || '头像上传失败')
    }
    options.onError?.(error)
  } finally {
    uploading.value = false
  }
}

/** 预加载图片地址：onload 才算上传链路可用；超时或加载失败时给出明确提示 */
function preloadImage(url) {
  return new Promise((resolve, reject) => {
    const image = new Image()
    const timer = window.setTimeout(() => {
      image.onload = null
      image.onerror = null
      reject(new Error('图片上传成功但加载超时，请稍后重试'))
    }, 10000)
    image.onload = () => {
      window.clearTimeout(timer)
      resolve()
    }
    image.onerror = () => {
      window.clearTimeout(timer)
      reject(new Error('图片上传成功但无法显示，请稍后重试'))
    }
    image.src = url
  })
}

/* ---------- 提交 ---------- */
async function submit() {
  if (saving.value || loadingDetail.value || uploading.value) return
  if (!formRef.value) return

  // 与后端一致：先去除首尾空格，再进行长度与必填校验
  form.username = (form.username || '').trim()
  form.name = (form.name || '').trim()
  form.phone = (form.phone || '').trim()
  form.exprList.forEach((item) => {
    item.company = (item.company || '').trim()
    item.job = (item.job || '').trim()
  })

  try {
    await formRef.value.validate()
  } catch {
    return
  }

  const payload = {
    username: form.username,
    name: form.name,
    gender: Number(form.gender),
    phone: form.phone,
    job: form.job ?? null,
    salary: form.salary === null || form.salary === undefined || form.salary === ''
      ? null
      : Number(form.salary),
    entryDate: form.entryDate || null,
    deptId: form.deptId ?? null,
    image: form.image || null,
    exprList: form.exprList.map((item) => ({
      begin: item.begin || null,
      end: item.end || null,
      company: item.company,
      job: item.job
    }))
  }
  // 密码不做 trim；未填写（或全空白）时不提交，后端新增用初始密码、修改保持原密码
  if (form.password && form.password.trim()) {
    payload.password = form.password
  }

  saving.value = true
  try {
    if (isEdit.value) {
      payload.id = Number(props.employeeId)
      await updateEmployee(payload)
      ElMessage.success('员工信息已更新')
    } else {
      await createEmployee(payload)
      ElMessage.success('员工已添加')
    }
    emit('saved')
    visible.value = false
  } catch {
    // 错误提示已由请求层统一处理
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <IosModal
    v-model="visible"
    :title="modalTitle"
    :width="720"
    :close-on-click-modal="false"
    :close-on-press-escape="!saving"
  >
    <div v-loading="loadingDetail" class="emp-form-body">
      <p class="ios-form-intro">
        {{ isEdit ? '修改员工的基本信息、任职情况与工作经历。' : '填写员工信息并保存，带 * 的为必填项。' }}
      </p>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        class="emp-form"
        @submit.prevent
      >
        <!-- 头像 -->
        <section class="ios-form-group">
          <h3 class="ios-form-group__title">员工头像</h3>
          <div class="ios-form-card avatar-card">
            <div class="avatar-editor">
              <el-upload
                class="avatar-uploader"
                :show-file-list="false"
                accept="image/png,image/jpeg"
                :before-upload="beforeUpload"
                :http-request="handleUpload"
                :disabled="uploading"
              >
                <div class="avatar-wrap" :class="{ uploading }">
                  <EmployeeAvatar
                    :name="form.name || form.username || '新'"
                    :src="form.image"
                    :size="84"
                  />
                  <span class="avatar-mask">{{ uploading ? '上传中...' : '更换头像' }}</span>
                </div>
              </el-upload>
              <div class="avatar-tips">
                <p class="avatar-tip-text">支持 PNG / JPG / JPEG，不超过 2MB，建议尺寸 300 × 300。</p>
                <el-button
                  v-if="form.image"
                  link
                  type="danger"
                  size="small"
                  :icon="Delete"
                  @click="form.image = ''"
                >
                  移除头像
                </el-button>
              </div>
            </div>
          </div>
        </section>

        <!-- 基本信息 -->
        <section class="ios-form-group">
          <h3 class="ios-form-group__title">基本信息</h3>
          <div class="ios-form-card">
            <div class="ios-form-grid">
              <el-form-item label="姓名" prop="name">
                <el-input v-model="form.name" placeholder="请输入 2-10 位姓名" maxlength="10" />
              </el-form-item>
              <el-form-item label="用户名" prop="username">
                <el-input v-model="form.username" placeholder="2-20 位字母" maxlength="20" />
              </el-form-item>
              <el-form-item label="性别" prop="gender">
                <el-radio-group v-model="form.gender" class="ios-segmented">
                  <el-radio-button v-for="item in GENDER_OPTIONS" :key="item.value" :value="item.value">
                    {{ item.label }}
                  </el-radio-button>
                </el-radio-group>
              </el-form-item>
              <el-form-item label="手机号" prop="phone">
                <el-input v-model="form.phone" placeholder="请输入 11 位手机号" maxlength="11" />
              </el-form-item>
              <el-form-item label="登录密码" prop="password">
                <el-input
                  v-model="form.password"
                  type="password"
                  show-password
                  maxlength="20"
                  autocomplete="new-password"
                  :placeholder="isEdit ? '留空表示不修改' : '6-20 位，不填默认 123456'"
                />
              </el-form-item>
              <p class="password-hint ios-span-2">
                {{
                  isEdit
                    ? '不修改请留空；填写后将更新该员工的登录密码。'
                    : '未填写时使用系统初始密码 123456。'
                }}
              </p>
            </div>
          </div>
        </section>

        <!-- 任职信息 -->
        <section class="ios-form-group">
          <h3 class="ios-form-group__title">任职信息</h3>
          <div class="ios-form-card">
            <div class="ios-form-grid">
              <el-form-item label="所属部门" prop="deptId">
                <el-select
                  v-model="form.deptId"
                  placeholder="未分配部门"
                  clearable
                  filterable
                  style="width: 100%"
                >
                  <el-option
                    v-for="dept in departments"
                    :key="dept.id"
                    :label="dept.name"
                    :value="dept.id"
                  />
                </el-select>
              </el-form-item>
              <el-form-item label="职位" prop="job">
                <el-select v-model="form.job" placeholder="未设置职位" clearable style="width: 100%">
                  <el-option
                    v-for="job in JOB_OPTIONS"
                    :key="job.value"
                    :label="job.label"
                    :value="job.value"
                  />
                </el-select>
                <p v-if="originalPosition" class="ios-field-tip">
                  原职位为「{{ originalPosition }}」，不在标准职位中，保存后会清空。
                </p>
              </el-form-item>
              <el-form-item label="薪资" prop="salary">
                <el-input-number
                  v-model="form.salary"
                  class="salary-input"
                  :min="0"
                  :max="99999999.99"
                  :precision="2"
                  :step="500"
                  :controls="false"
                  placeholder="请输入薪资"
                  style="width: 100%"
                />
              </el-form-item>
              <el-form-item label="入职日期" prop="entryDate">
                <el-date-picker
                  v-model="form.entryDate"
                  type="date"
                  value-format="YYYY-MM-DD"
                  format="YYYY-MM-DD"
                  placeholder="请选择入职日期"
                  style="width: 100%"
                />
              </el-form-item>
            </div>
          </div>
        </section>

        <!-- 工作经历 -->
        <section class="ios-form-group">
          <div class="group-head">
            <h3 class="ios-form-group__title">工作经历</h3>
            <el-button link type="primary" :icon="Plus" class="expr-add" @click="addExperience">
              添加经历
            </el-button>
          </div>
          <div class="ios-form-card expr-group">
            <p class="ios-field-tip expr-tip">
              保存时会整体替换该员工的工作经历，未填写结束日期表示至今。
            </p>

            <div v-if="form.exprList.length" class="expr-list">
              <div v-for="(item, index) in form.exprList" :key="index" class="expr-card">
                <div class="expr-head">
                  <span class="expr-index">经历 {{ index + 1 }}</span>
                  <el-button link type="danger" :icon="Delete" @click="removeExperience(index)">
                    删除
                  </el-button>
                </div>
                <div class="ios-form-grid">
                  <el-form-item label="公司名称" :prop="`exprList.${index}.company`">
                    <el-input v-model="item.company" placeholder="请输入公司名称" maxlength="50" />
                  </el-form-item>
                  <el-form-item label="工作职位" :prop="`exprList.${index}.job`">
                    <el-input v-model="item.job" placeholder="请输入工作职位" maxlength="50" />
                  </el-form-item>
                  <el-form-item label="开始日期" :prop="`exprList.${index}.begin`">
                    <el-date-picker
                      v-model="item.begin"
                      type="date"
                      value-format="YYYY-MM-DD"
                      format="YYYY-MM-DD"
                      placeholder="请选择开始日期"
                      style="width: 100%"
                      @change="onBeginChange(index)"
                    />
                  </el-form-item>
                  <el-form-item label="结束日期" :prop="`exprList.${index}.end`">
                    <el-date-picker
                      v-model="item.end"
                      type="date"
                      value-format="YYYY-MM-DD"
                      format="YYYY-MM-DD"
                      placeholder="至今（可不填）"
                      style="width: 100%"
                    />
                  </el-form-item>
                </div>
              </div>
            </div>
            <button v-else type="button" class="expr-empty" @click="addExperience">
              <el-icon :size="18"><Plus /></el-icon>
              <span>暂无工作经历，点击添加</span>
            </button>
          </div>
        </section>

        <div class="ios-note ios-note--info emp-form-note">
          <el-icon><InfoFilled /></el-icon>
          <span>
            姓名必填且为 2-10 位；用户名必填且为 2-20 位、仅限字母；手机号必填且为 1 开头的 11 位数字；登录密码选填，填写时需为 6-20 位。薪资选填，填写时需为非负数且最多 8 位整数、2 位小数；入职日期、所属部门与职位均可留空。工作经历保存时整体替换，开始日期必填，结束日期选填且不得早于开始日期。
          </span>
        </div>
      </el-form>
    </div>

    <template #footer>
      <div class="ios-modal-actions">
        <el-button @click="visible = false">取消</el-button>
        <el-button
          type="primary"
          :loading="saving"
          :disabled="loadingDetail || uploading"
          @click="submit"
        >
          {{ isEdit ? '保存修改' : '创建员工' }}
        </el-button>
      </div>
    </template>
  </IosModal>
</template>

<style scoped>
/* ---------- 表单主体（IosModal Body 内） ---------- */
.emp-form-body {
  position: relative;
  min-height: 160px;
}

.emp-form-note {
  margin: 8px 0 6px;
}

/* 头像分组：独立卡片，保留 84px 圆形头像与上传遮罩 */
.avatar-card {
  padding: 18px 16px;
}

.avatar-editor {
  display: flex;
  align-items: center;
  gap: 18px;
  min-width: 0;
}

.avatar-uploader {
  flex: 0 0 auto;
}

.avatar-uploader :deep(.el-upload) {
  padding: 4px;
  border-radius: 50%;
  background: linear-gradient(
    140deg,
    rgba(0, 122, 255, 0.55),
    rgba(175, 82, 222, 0.42) 55%,
    rgba(48, 176, 199, 0.5)
  );
  box-shadow: 0 14px 28px -18px rgba(0, 122, 255, 0.72);
  transition:
    transform var(--dur-2) var(--ease-ios),
    box-shadow var(--dur-2) var(--ease-ios);
}

.avatar-uploader :deep(.el-upload:hover) {
  transform: translateY(-1px);
  box-shadow: 0 18px 32px -18px rgba(0, 122, 255, 0.8);
}

.avatar-wrap {
  position: relative;
  width: 84px;
  height: 84px;
  border-radius: 50%;
  overflow: hidden;
  cursor: pointer;
  background: rgba(255, 255, 255, 0.8);
  transition: transform var(--dur-2) var(--ease-ios);
}

.avatar-wrap:active {
  transform: scale(0.97);
}

.avatar-wrap :deep(.emp-avatar) {
  box-shadow: none;
}

.avatar-mask {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(15, 23, 42, 0.46);
  backdrop-filter: blur(6px) saturate(140%);
  -webkit-backdrop-filter: blur(6px) saturate(140%);
  color: #fff;
  font-size: 12px;
  font-weight: 600;
  opacity: 0;
  transition: opacity var(--dur-2) var(--ease-out);
}

.avatar-wrap:hover .avatar-mask,
.avatar-wrap.uploading .avatar-mask {
  opacity: 1;
}

@media (hover: none) {
  .avatar-mask {
    opacity: 1;
    background: rgba(15, 23, 42, 0.4);
  }
}

.avatar-tips {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  min-width: 0;
}

.avatar-tip-text {
  margin: 0;
  font-size: 12.5px;
  line-height: 1.65;
  color: var(--c-text-2);
}

.avatar-tips :deep(.el-button.is-link) {
  margin-top: 4px;
  margin-left: -8px;
  padding: 4px 8px;
  border-radius: 999px;
  font-size: 12.5px;
}

.avatar-tips :deep(.el-button.is-link:hover) {
  background: rgba(255, 59, 48, 0.08);
}

/* 密码提示：独占一行的辅助说明 */
.password-hint {
  margin: -8px 2px 16px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--c-text-2);
}

/* ---------- 工作经历 ---------- */
.group-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 8px;
  padding: 0 8px 0 12px;
}

.group-head .ios-form-group__title {
  padding: 0;
}

.expr-add.el-button.is-link {
  height: 30px;
  padding: 0 12px;
  border-radius: 999px;
  background: rgba(0, 122, 255, 0.1);
  font-size: 12.5px;
  font-weight: 600;
}

.expr-add.el-button.is-link:hover {
  background: rgba(0, 122, 255, 0.16);
}

.expr-tip {
  margin: 0 0 14px;
}

.expr-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-bottom: 14px;
}

.expr-card {
  padding: 12px 14px 0;
  border: 1px solid rgba(60, 60, 67, 0.06);
  border-radius: 16px;
  background: rgba(120, 120, 128, 0.06);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.55);
}

.expr-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 8px;
}

.expr-index {
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(0, 122, 255, 0.12);
  color: var(--ios-blue-active);
  font-size: 12px;
  font-weight: 700;
}

.expr-head :deep(.el-button.is-link) {
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 12.5px;
}

.expr-head :deep(.el-button.is-link:hover) {
  background: rgba(255, 59, 48, 0.08);
}

/* 空态：iOS 浅灰虚线圆角卡片 */
.expr-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  width: 100%;
  margin-bottom: 14px;
  padding: 20px 16px;
  border: 1.5px dashed rgba(60, 60, 67, 0.2);
  border-radius: 16px;
  background: rgba(120, 120, 128, 0.05);
  color: var(--c-text-2);
  font-family: inherit;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition:
    border-color var(--dur-2) var(--ease-out),
    color var(--dur-2) var(--ease-out),
    background-color var(--dur-2) var(--ease-out),
    transform var(--dur-1) var(--ease-out);
}

.expr-empty:hover {
  border-color: rgba(0, 122, 255, 0.42);
  background: rgba(0, 122, 255, 0.06);
  color: var(--ios-blue);
}

.expr-empty:active {
  transform: scale(0.985);
}

/* ---------- 移动端 ---------- */
@media (max-width: 560px) {
  .password-hint {
    margin-top: -4px;
  }

  .avatar-editor {
    gap: 14px;
  }

  .avatar-tip-text {
    font-size: 12px;
  }

  .expr-card {
    padding: 12px 12px 0;
  }
}
</style>
