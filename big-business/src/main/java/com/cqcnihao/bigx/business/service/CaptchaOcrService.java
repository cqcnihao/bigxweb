package com.cqcnihao.bigx.business.service;

/**
 * 离网 OCR 验证码识别（tess4j / Tesseract，识别过程完全本地，无外网请求）。
 *
 * <p>使用前提：本地放置语言包 traineddata（离网环境提前下载，放到 tessdata 目录）：
 * <pre>
 *   https://github.com/tesseract-ocr/tessdata_fast
 *   eng.traineddata（英文数字）、chi_sim.traineddata（简体中文）
 * </pre>
 * 目录查找顺序：big.ocr.tessdata-path → 环境变量 TESSDATA_PREFIX → ${user.dir}/tessdata
 */
public interface CaptchaOcrService {

    /**
     * 识别验证码图片（内部做放大/灰度/Otsu 二值化预处理，适合低分辨率干扰型验证码）。
     *
     * @param imageBytes 图片字节（png/jpg/bmp）
     * @return 识别出的文本（已按字符白名单过滤）
     */
    String recognizeCaptcha(byte[] imageBytes);

    /**
     * 通用 OCR：单行文本识别（不做验证码专用预处理）。
     */
    String recognizeText(byte[] imageBytes);
}
