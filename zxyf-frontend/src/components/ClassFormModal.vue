<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'

import { createClass, fetchClass, updateClass } from '@/api/clazz'
import { SUBJECT_OPTIONS } from '@/constants'

import IosModal from '@/components/IosModal.vue'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  classId: { type: [Number, String], default: null },
  employees: { type: Array, default: () => [] },
  employeesFailed: { type: Boolean, default: false }
})

const emit = defineEmits(['update:modelValue', 'saved'])

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

const isEdit = computed(
  () => props.classId !== null && props.classId !== undefined && props.classId !== ''
)
const modalTitle = computed(() => (isEdit.value ? '编辑班级' : '新增班级'))

/* ---------- 表单数据 ---------- */
const formRef = ref(null)
const loadingDetail = ref(false)
const saving = ref(false)

function emptyForm() {
  return {
    name: '',
    room: '',
    subject: null,
    masterId: null,
    beginDate: '',
    endDate: ''
  }
}

const form = reactive(emptyForm())

const nameLength = computed(() => (form.name || '').length)

function applyClass(data) {
  Object.assign(form, {
    name: data?.name || '',
    room: data?.room || '',
    subject: data?.subject ?? null,
    masterId: data?.masterId ?? null,
    beginDate: data?.beginDate || '',
    endDate: data?.endDate || ''
  })
}

async function initForm() {
  Object.assign(form, emptyForm())
  if (isEdit.value) {
    loadingDetail.value = true
    try {
      const data = await fetchClass(props.classId)
      applyClass(data)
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
  () => [props.modelValue, props.classId],
  ([open]) => {
    if (open) initForm()
  }
)

/* ---------- 校验规则（与后端契约保持一致，提交前再 trim） ---------- */
function validateName(rule, value, callback) {
  const name = (value || '').trim()
  if (!name) {
    callback(new Error('请输入班级名称'))
    return
  }
  if (name.length < 2 || name.length > 30) {
    callback(new Error('班级名称长度必须为 2-30 位'))
    return
  }
  callback()
}

function validateRoom(rule, value, callback) {
  if ((value || '').trim().length > 20) {
    callback(new Error('教室名称长度不能超过 20 位'))
    return
  }
  callback()
}

function validateEndDate(rule, value, callback) {
  if (!value) {
    callback(new Error('请选择结课日期'))
    return
  }
  if (form.beginDate && value < form.beginDate) {
    callback(new Error('结课日期不能早于开班日期'))
    return
  }
  callback()
}

const rules = {
  name: [{ required: true, validator: validateName, trigger: ['blur', 'change'] }],
  room: [{ validator: validateRoom, trigger: ['blur', 'change'] }],
  beginDate: [{ required: true, message: '请选择开班日期', trigger: 'change' }],
  endDate: [{ required: true, validator: validateEndDate, trigger: ['change', 'blur'] }]
}

function onBeginChange() {
  nextTick(() => {
    formRef.value?.validateField('endDate').catch(() => {})
  })
}

/* ---------- 提交 ---------- */
async function submit() {
  if (saving.value || loadingDetail.value) return
  if (!formRef.value) return

  form.name = (form.name || '').trim()
  form.room = (form.room || '').trim()

  try {
    await formRef.value.validate()
  } catch {
    return
  }

  const payload = {
    name: form.name,
    room: form.room || null,
    beginDate: form.beginDate || null,
    endDate: form.endDate || null,
    masterId: form.masterId ?? null,
    subject: form.subject ?? null
  }

  saving.value = true
  try {
    if (isEdit.value) {
      await updateClass({ ...payload, id: Number(props.classId) })
      ElMessage.success('班级信息已更新')
    } else {
      await createClass(payload)
      ElMessage.success('班级已创建')
    }
    emit('saved')
    visible.value = false
  } catch {
    // 错误提示已由请求层统一处理（如：班主任不存在、班级不存在）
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
    <div v-loading="loadingDetail" class="class-form-body">
      <p class="ios-form-intro">
        {{ isEdit ? '修改班级的基础信息与开班安排。' : '填写班级信息并保存，带 * 的为必填项。' }}
      </p>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        scroll-to-error
        class="class-form"
        @submit.prevent
      >
        <section class="ios-form-group">
          <h3 class="ios-form-group__title">班级信息</h3>
          <div class="ios-form-card">
            <div class="ios-form-grid">
              <el-form-item label="班级名称" prop="name" class="ios-span-2">
                <el-input
                  v-model="form.name"
                  placeholder="请输入 2-30 位班级名称"
                  maxlength="30"
                  clearable
                />
                <p class="ios-char-count" :class="{ 'is-warn': nameLength >= 30 }">
                  {{ nameLength }}/30
                </p>
              </el-form-item>
              <el-form-item label="教室" prop="room">
                <el-input
                  v-model="form.room"
                  placeholder="请输入教室名称，如：101"
                  maxlength="20"
                  clearable
                />
              </el-form-item>
              <el-form-item label="学科" prop="subject">
                <el-select
                  v-model="form.subject"
                  placeholder="请选择学科"
                  clearable
                  style="width: 100%"
                >
                  <el-option
                    v-for="item in SUBJECT_OPTIONS"
                    :key="item.value"
                    :label="item.label"
                    :value="item.value"
                  />
                </el-select>
              </el-form-item>
              <el-form-item label="班主任" prop="masterId">
                <el-select
                  v-model="form.masterId"
                  placeholder="请选择班主任"
                  clearable
                  filterable
                  style="width: 100%"
                >
                  <el-option
                    v-for="emp in employees"
                    :key="emp.id"
                    :label="emp.name"
                    :value="emp.id"
                  />
                </el-select>
                <p v-if="employeesFailed" class="ios-field-tip">
                  员工列表加载失败，暂时无法选择班主任，请稍后重试。
                </p>
              </el-form-item>
            </div>
          </div>
        </section>

        <section class="ios-form-group">
          <h3 class="ios-form-group__title">开班安排</h3>
          <div class="ios-form-card">
            <div class="ios-form-grid">
              <el-form-item label="开班日期" prop="beginDate">
                <el-date-picker
                  v-model="form.beginDate"
                  type="date"
                  value-format="YYYY-MM-DD"
                  format="YYYY-MM-DD"
                  placeholder="请选择开班日期"
                  style="width: 100%"
                  @change="onBeginChange"
                />
              </el-form-item>
              <el-form-item label="结课日期" prop="endDate">
                <el-date-picker
                  v-model="form.endDate"
                  type="date"
                  value-format="YYYY-MM-DD"
                  format="YYYY-MM-DD"
                  placeholder="请选择结课日期"
                  style="width: 100%"
                />
              </el-form-item>
            </div>
          </div>
        </section>

        <div class="ios-note ios-note--info">
          <el-icon><InfoFilled /></el-icon>
          <span>班级名称需为 2-30 位且不能与已有班级重名；教室名称不超过 20 位；开班日期与结课日期为必填项，且结课日期不能早于开班日期；教室、学科、班主任均可留空。班级状态由后端按当天日期自动计算：开班前为「未开班」、开班期间为「已开班」、结课后为「已结课」。</span>
        </div>
      </el-form>
    </div>

    <template #footer>
      <div class="ios-modal-actions">
        <el-button @click="visible = false">取消</el-button>
        <el-button
          type="primary"
          :loading="saving"
          :disabled="loadingDetail"
          @click="submit"
        >
          {{ isEdit ? '保存修改' : '创建班级' }}
        </el-button>
      </div>
    </template>
  </IosModal>
</template>

<style scoped>
/* loading 遮罩的定位容器：保留最小高度，避免加载时布局跳动 */
.class-form-body {
  position: relative;
  min-height: 180px;
}

/* 字数统计占满整行、靠右（.ios-char-count 基础样式见全局） */
.ios-char-count {
  width: 100%;
}
</style>
