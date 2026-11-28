/**
 * 全局常量集中管理（F12：收敛散落各处的魔法错误码 / 端点 / 本地存储键字符串）
 */

// 业务信封错误码（后端统一响应体 res.code）
export const ERROR_CODE_CLIENT_KEY_INVALID = 'CRY-4003'
export const ERROR_CODE_UNAUTHORIZED = '401'
export const ERROR_CODE_FORBIDDEN = '403'
export const ERROR_CODE_TOO_MANY_REQUESTS = '429'

// 端点
export const ENDPOINT_PUBLIC_KEY = '/auth/public-key'
export const ENDPOINT_CLIENT_KEY = '/crypto/sm2/client-key'

// 加密引导端点：信封加密依赖这些端点的结果（拉取服务端公钥 / 登记客户端密钥），
// 对它们加密会陷入「要加密先登记、要登记先加密」死循环，必须跳过加密拦截器
export const ENCRYPT_BOOTSTRAP_ENDPOINTS = [ENDPOINT_PUBLIC_KEY, ENDPOINT_CLIENT_KEY]

// localStorage 键名
export const STORAGE_KEY_TOKEN = 'token'
export const STORAGE_KEY_USER_INFO = 'userInfo'
export const STORAGE_KEY_TOKEN_EXPIRE_AT = 'tokenExpireAt'
