export const GENDER_OPTIONS = [
  { label: '男', value: 1 },
  { label: '女', value: 2 }
]

export const JOB_OPTIONS = [
  { label: '班主任', value: 1 },
  { label: '讲师', value: 2 },
  { label: '学工主管', value: 3 },
  { label: '教研主管', value: 4 },
  { label: '咨询师', value: 5 }
]

export const JOB_LABEL = Object.fromEntries(JOB_OPTIONS.map((item) => [item.value, item.label]))

export const JOB_TONES = { 1: 'indigo', 2: 'sky', 3: 'amber', 4: 'emerald', 5: 'pink' }

/** 学科编码：1 Java 2 大数据 3 前端 4 Python 5 人工智能 6 C++ 7 PHP 8 Go 9 软件测试 */
export const SUBJECT_OPTIONS = [
  { label: 'Java', value: 1 },
  { label: '大数据', value: 2 },
  { label: '前端', value: 3 },
  { label: 'Python', value: 4 },
  { label: '人工智能', value: 5 },
  { label: 'C++', value: 6 },
  { label: 'PHP', value: 7 },
  { label: 'Go', value: 8 },
  { label: '软件测试', value: 9 }
]

export const SUBJECT_LABEL = Object.fromEntries(SUBJECT_OPTIONS.map((item) => [item.value, item.label]))

export const SUBJECT_TONES = {
  1: 'indigo',
  2: 'sky',
  3: 'pink',
  4: 'amber',
  5: 'emerald',
  6: 'slate',
  7: 'sky',
  8: 'sky',
  9: 'amber'
}

export function resolveSubjectLabel(subject) {
  return SUBJECT_LABEL[subject] || ''
}

export function resolveSubjectTone(subject) {
  return SUBJECT_TONES[subject] || 'slate'
}

/** 学历编码：1 初中 2 高中 3 大专 4 本科 5 硕士 6 博士 */
export const DEGREE_OPTIONS = [
  { label: '初中', value: 1 },
  { label: '高中', value: 2 },
  { label: '大专', value: 3 },
  { label: '本科', value: 4 },
  { label: '硕士', value: 5 },
  { label: '博士', value: 6 }
]

export const DEGREE_LABEL = Object.fromEntries(DEGREE_OPTIONS.map((item) => [item.value, item.label]))

export const DEGREE_TONES = {
  1: 'slate',
  2: 'sky',
  3: 'sky',
  4: 'indigo',
  5: 'amber',
  6: 'emerald'
}

export function resolveDegreeLabel(degree) {
  return DEGREE_LABEL[degree] || ''
}

export function resolveDegreeTone(degree) {
  return DEGREE_TONES[degree] || 'slate'
}

/** 班级状态由后端按当天日期实时计算：未开班 / 已开班 / 已结课 */
export const CLASS_STATUS_TONES = {
  未开班: 'sky',
  已开班: 'emerald',
  已结课: 'slate'
}

export function resolveClassStatusTone(status) {
  return CLASS_STATUS_TONES[status] || 'slate'
}

export const JOB_COLORS = { 1: '#007aff', 2: '#af52de', 3: '#ff9500', 4: '#34c759', 5: '#ff2d55' }

export const UNKNOWN_JOB_COLOR = '#8e8e93'

/** 职位展示：标准职位优先，历史非标准职位回退到 position 文本 */
export function resolveJobLabel(employee) {
  if (!employee) return ''
  if (employee.job && JOB_LABEL[employee.job]) return JOB_LABEL[employee.job]
  return employee.position || ''
}

export function resolveJobTone(employee) {
  if (employee?.job && JOB_TONES[employee.job]) return JOB_TONES[employee.job]
  return 'slate'
}

export const AVATAR_GRADIENTS = [
  'linear-gradient(145deg, #5aa9ff, #007aff)',
  'linear-gradient(145deg, #5fe08a, #34c759)',
  'linear-gradient(145deg, #ffb44d, #ff9500)',
  'linear-gradient(145deg, #cf8ef0, #af52de)',
  'linear-gradient(145deg, #ff7a9a, #ff2d55)',
  'linear-gradient(145deg, #62c9dd, #30b0c7)',
  'linear-gradient(145deg, #8b89f0, #5856d6)',
  'linear-gradient(145deg, #7cc0ff, #0062cc)'
]

/** 根据种子字符串稳定地挑选一组渐变色 */
export function pickGradient(seed) {
  const text = seed == null ? '' : String(seed)
  let hash = 0
  for (let i = 0; i < text.length; i += 1) {
    hash = (hash * 31 + text.charCodeAt(i)) >>> 0
  }
  return AVATAR_GRADIENTS[hash % AVATAR_GRADIENTS.length]
}
