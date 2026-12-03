import request from './request'

/**
 * 离网 OCR 识别（Tesseract 本地识别，无外网请求）
 *
 * 注意：multipart/form-data 上传不走国密加密信封（_skipEncrypt），
 * 后端 OcrController 未启用 @SmEncrypt，明文 multipart 直传。
 * OCR 首次调用含 native 库解压加载（可达数十秒），单独放宽超时。
 */
export function recognizeCaptcha(file, onProgress) {
  const formData = new FormData()
  formData.append('file', file)
  return request.post('/api/ocr/captcha', formData, {
    _skipEncrypt: true,
    timeout: 60000,
    headers: { 'Content-Type': 'multipart/form-data' },
    onUploadProgress: onProgress
  })
}

export function recognizeText(file, onProgress) {
  const formData = new FormData()
  formData.append('file', file)
  return request.post('/api/ocr/text', formData, {
    _skipEncrypt: true,
    timeout: 60000,
    headers: { 'Content-Type': 'multipart/form-data' },
    onUploadProgress: onProgress
  })
}
