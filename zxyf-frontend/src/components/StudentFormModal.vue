<script setup>
/**
 * 学员新增 / 编辑窗口（居中模态窗口，编辑学员为全站表单视觉基准）
 */
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'

import { createStudent, fetchStudent, updateStudent } from '@/api/student'
import { DEGREE_OPTIONS, GENDER_OPTIONS } from '@/constants'
import IosModal from './IosModal.vue'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  studentId: { type: [Number, String], default: null },
  classes: { type: Array, default: () => [] },
  classesFailed: { type: Boolean, default: false }
})

const emit = defineEmits(['update:modelValue', 'saved'])

const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

const isEdit = computed(
  () => props.studentId !== null && props.studentId !== undefined && props.studentId !== ''
)
const modalTitle = computed(() => (isEdit.value ? '编辑学员' : '新增学员'))

/* ---------- 表单数据 ---------- */
const formRef = ref(null)
const loadingDetail = ref(false)
const saving = ref(false)
const violation = reactive({ count: 0, score: 0 })

function emptyForm() {
  return {
    name: '',
    no: '',
    gender: 1,
    phone: '',
    degree: null,
    idCard: '',
    isCollege: 0,
    address: '',
    graduationDate: '',
    clazzId: null
  }
}

const form = reactive(emptyForm())
const addressLength = computed(() => (form.address || '').length)

function applyStudent(data) {
  Object.assign(form, {
    name: data?.name || '',
    no: data?.no || '',
    gender: data?.gender === 2 ? 2 : 1,
    phone: data?.phone || '',
    degree: data?.degree ?? null,
    idCard: data?.idCard || '',
    isCollege: data?.isCollege === 1 ? 1 : 0,
    address: data?.address || '',
    graduationDate: data?.graduationDate || '',
    clazzId: data?.clazzId ?? null
  })
  violation.count = Number(data?.violationCount) || 0
  violation.score = Number(data?.violationScore) || 0
}

async function initForm() {
  Object.assign(form, emptyForm())
  violation.count = 0
  violation.score = 0
  if (isEdit.value) {
    loadingDetail.value = true
    try {
      const data = await fetchStudent(props.studentId)
      applyStudent(data)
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
  () => [props.modelValue, props.studentId],
  ([open]) => {
    if (open) initForm()
  }
)

/* ---------- 校验规则（与后端契约保持一致，提交前再 trim） ---------- */
function validateName(rule, value, callback) {
  const name = (value || '').trim()
  if (!name) {
    callback(new Error('请输入学员姓名'))
    return
  }
  if (name.length < 2 || name.length > 20) {
    callback(new Error('学员姓名长度必须为 2-20 位'))
    return
  }
  callback()
}

function validateNo(rule, value, callback) {
  const no = (value || '').trim()
  if (!no) {
    callback(new Error('请输入学号'))
    return
  }
  if (no.length < 2 || no.length > 20) {
    callback(new Error('学号长度必须为 2-20 位'))
    return
  }
  callback()
}

function validatePhone(rule, value, callback) {
  const phone = (value || '').trim()
  if (!phone) {
    callback(new Error('请输入手机号'))
    return
  }
  if (!/^\d{11}$/.test(phone)) {
    callback(new Error('手机号格式错误，请输入 11 位数字'))
    return
  }
  callback()
}

function validateIdCard(rule, value, callback) {
  const idCard = (value || '').trim()
  if (!idCard) {
    callback()
    return
  }
  if (!/^(?:\d{15}|\d{17}[\dXx])$/.test(idCard)) {
    callback(new Error('身份证号格式错误，应为 15 位或 18 位'))
    return
  }
  callback()
}

function validateAddress(rule, value, callback) {
  if ((value || '').trim().length > 100) {
    callback(new Error('住址长度不能超过 100 位'))
    return
  }
  callback()
}

const rules = {
  name: [{ required: true, validator: validateName, trigger: ['blur', 'change'] }],
  no: [{ required: true, validator: validateNo, trigger: ['blur', 'change'] }],
  gender: [{ required: true, message: '请选择性别', trigger: 'change' }],
  phone: [{ required: true, validator: validatePhone, trigger: ['blur', 'change'] }],
  idCard: [{ validator: validateIdCard, trigger: ['blur', 'change'] }],
  address: [{ validator: validateAddress, trigger: ['blur', 'change'] }]
}

/* ---------- 提交 ---------- */
async function submit() {
  if (saving.value || loadingDetail.value) return
  if (!formRef.value) return

  form.name = (form.name || '').trim()
  form.no = (form.no || '').trim()
  form.phone = (form.phone || '').trim()
  form.idCard = (form.idCard || '').trim()
  form.address = (form.address || '').trim()

  try {
    await formRef.value.validate()
  } catch {
    return
  }

  const payload = {
    name: form.name,
    no: form.no,
    gender: Number(form.gender),
    phone: form.phone,
    degree: form.degree === null || form.degree === undefined || form.degree === '' ? null : Number(form.degree),
    idCard: form.idCard || null,
    isCollege: Number(form.isCollege ?? 0),
    address: form.address || null,
    graduationDate: form.graduationDate || null,
    clazzId:
      form.clazzId === null || form.clazzId === undefined || form.clazzId === ''
        ? null
        : Number(form.clazzId)
  }

  saving.value = true
  try {
    if (isEdit.value) {
      await updateStudent({ ...payload, id: Number(props.studentId) })
      ElMessage.success('学员信息已更新')
    } else {
      await createStudent(payload)
      ElMessage.success('学员已添加')
    }
    emit('saved')
    visible.value = false
  } catch {
    // 错误提示已由请求层统一处理（如：学号已存在、班级不存在、学员不存在）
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
    <div v-loading="loadingDetail" class="student-modal">
      <p class="ios-form-intro">
        {{
          isEdit
            ? '修改学员的基本信息、学历与班级归属，带 * 的为必填项。'
            : '填写学员信息并保存，带 * 的为必填项。'
        }}
      </p>

      <div class="ios-note ios-note--warning">
        <el-icon><WarningFilled /></el-icon>
        <span v-if="isEdit">
          当前违纪 <strong>{{ violation.count }}</strong> 次 · 累计扣分
          <strong>{{ violation.score }}</strong> 分；违纪记录请通过列表中的「违纪处理」维护。
        </span>
        <span v-else>
          新建学员默认无违纪记录；保存后可通过列表中的「违纪处理」维护违纪情况。
        </span>
      </div>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        class="student-form"
        @submit.prevent
      >
        <!-- 基本信息 -->
        <section class="ios-form-group">
          <h3 class="ios-form-group__title">基本信息</h3>
          <div class="ios-form-card">
            <div class="ios-form-grid">
              <el-form-item label="姓名" prop="name">
                <el-input
                  v-model="form.name"
                  placeholder="请输入 2-20 位学员姓名"
                  maxlength="20"
                  clearable
                />
              </el-form-item>
              <el-form-item label="学号" prop="no">
                <el-input
                  v-model="form.no"
                  placeholder="请输入 2-20 位学号"
                  maxlength="20"
                  clearable
                />
              </el-form-item>
              <el-form-item label="性别" prop="gender">
                <el-radio-group v-model="form.gender" class="ios-segmented">
                  <el-radio-button
                    v-for="item in GENDER_OPTIONS"
                    :key="item.value"
                    :value="item.value"
                  >
                    {{ item.label }}
                  </el-radio-button>
                </el-radio-group>
              </el-form-item>
              <el-form-item label="手机号" prop="phone">
                <el-input
                  v-model="form.phone"
                  placeholder="请输入 11 位手机号"
                  maxlength="11"
                  clearable
                />
              </el-form-item>
              <el-form-item label="学历" prop="degree">
                <el-select
                  v-model="form.degree"
                  placeholder="请选择学历"
                  clearable
                  style="width: 100%"
                >
                  <el-option
                    v-for="item in DEGREE_OPTIONS"
                    :key="item.value"
                    :label="item.label"
                    :value="item.value"
                  />
                </el-select>
              </el-form-item>
              <el-form-item label="所属班级" prop="clazzId">
                <el-select
                  v-model="form.clazzId"
                  placeholder="请选择所属班级"
                  clearable
                  filterable
                  style="width: 100%"
                >
                  <el-option
                    v-for="clazz in classes"
                    :key="clazz.id"
                    :label="clazz.name"
                    :value="clazz.id"
                  />
                </el-select>
                <p v-if="classesFailed" class="ios-field-tip">
                  班级列表加载失败，暂时无法选择班级，可留空稍后调整。
                </p>
              </el-form-item>
            </div>
          </div>
        </section>

        <!-- 证件与住址 -->
        <section class="ios-form-group">
          <h3 class="ios-form-group__title">证件与住址</h3>
          <div class="ios-form-card">
            <div class="ios-form-grid">
              <el-form-item label="身份证号" prop="idCard">
                <el-input
                  v-model="form.idCard"
                  placeholder="请输入 15 或 18 位身份证号"
                  maxlength="18"
                  clearable
                />
              </el-form-item>
              <el-form-item label="是否毕业" prop="isCollege">
                <el-radio-group v-model="form.isCollege" class="ios-segmented">
                  <el-radio-button :value="1">是</el-radio-button>
                  <el-radio-button :value="0">否</el-radio-button>
                </el-radio-group>
              </el-form-item>
              <el-form-item label="毕业日期" prop="graduationDate">
                <el-date-picker
                  v-model="form.graduationDate"
                  type="date"
                  value-format="YYYY-MM-DD"
                  format="YYYY-MM-DD"
                  placeholder="请选择毕业日期"
                  style="width: 100%"
                />
              </el-form-item>
              <el-form-item label="住址" prop="address" class="ios-span-2">
                <el-input
                  v-model="form.address"
                  type="textarea"
                  :rows="3"
                  resize="none"
                  maxlength="100"
                  placeholder="请输入住址（不超过 100 字）"
                />
                <span class="ios-char-count" :class="{ 'is-warn': addressLength >= 90 }">
                  {{ addressLength }}/100
                </span>
              </el-form-item>
            </div>
          </div>
        </section>

        <div class="ios-note ios-note--info">
          <el-icon><InfoFilled /></el-icon>
          <span>
            学号需唯一；手机号为 11 位数字；身份证号选填，填写时需为 15 位或 18 位（18 位末位可为 X）。
            学历、身份证号、毕业日期、住址与所属班级均可留空。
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
          :disabled="loadingDetail"
          @click="submit"
        >
          {{ isEdit ? '保存修改' : '创建学员' }}
        </el-button>
      </div>
    </template>
  </IosModal>
</template>

<style scoped>
.student-modal {
  min-height: 160px;
}

.student-form :deep(.ios-field-tip) {
  width: 100%;
}

@media (max-width: 560px) {
  .student-modal {
    min-height: 120px;
  }
}
</style>
