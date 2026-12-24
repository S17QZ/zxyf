import http from './http'

/** 上传头像图片：POST /upload，multipart/form-data，字段名 file，成功返回图片 URL */
export function uploadImage(file) {
  const formData = new FormData()
  formData.append('file', file)
  return http.post('/upload', formData, { timeout: 60000 })
}
