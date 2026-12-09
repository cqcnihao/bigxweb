import CryptoJS from 'crypto-js'

/**
 * 增量计算文件 MD5（不新增依赖，复用项目已有的 crypto-js）。
 * 分块读取避免大文件一次性载入内存；回调可用于展示摘要计算进度。
 *
 * 后端仅把 md5 作为秒传/续传的业务标识（不做内容可信校验），
 * 因此这里用标准 MD5 摘要即可满足判定需求。
 */
export function calcFileMd5(file, onProgress) {
  return new Promise((resolve, reject) => {
    const md5 = CryptoJS.algo.MD5.create()
    const blockSize = 4 * 1024 * 1024
    let offset = 0

    const readNext = () => {
      if (offset >= file.size) {
        resolve(md5.finalize().toString())
        return
      }
      const end = Math.min(offset + blockSize, file.size)
      const reader = new FileReader()
      reader.onload = () => {
        try {
          md5.update(CryptoJS.lib.WordArray.create(new Uint8Array(reader.result)))
          offset = end
          onProgress && onProgress(Math.round((offset / file.size) * 100))
          readNext()
        } catch (e) {
          reject(e)
        }
      }
      reader.onerror = () => reject(reader.error || new Error('文件摘要计算失败'))
      reader.readAsArrayBuffer(file.slice(offset, end))
    }

    readNext()
  })
}
