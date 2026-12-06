import request from './request'

export function getCaptcha() {
  return request.get('/auth/captcha')
}

/**
 * AJ-Captcha 获取滑动拼图底图（后端 @SmPlain，明文交互，跳过 SM4 信封）
 */
export function getSlideCaptcha() {
  return request.post('/auth/captcha/get', { captchaType: 'blockPuzzle' }, { _skipEncrypt: true })
}

/**
 * AJ-Captcha 核对滑块位置，成功后前端据此换取 captchaVerification 凭证
 */
export function checkSlideCaptcha(data) {
  return request.post('/auth/captcha/check', data, { _skipEncrypt: true })
}

export function login(data) {
  return request.post('/auth/login', data)
}

export function logout() {
  return request.post('/auth/logout')
}

export function getCurrentUser() {
  return request.get('/auth/me')
}

/** 个人资料（当前登录人完整信息） */
export function getProfile() {
  return request.get('/auth/profile')
}

/** 修改个人资料（仅昵称/邮箱/手机号） */
export function updateProfile(data) {
  return request.put('/auth/profile', data)
}

/** 修改密码（成功后旧会话失效，需重新登录） */
export function changePassword(data) {
  return request.put('/auth/profile/password', data)
}
