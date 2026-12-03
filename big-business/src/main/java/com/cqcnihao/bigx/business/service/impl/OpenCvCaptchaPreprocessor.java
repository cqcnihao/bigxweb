package com.cqcnihao.bigx.business.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.bytedeco.javacpp.BytePointer;
import org.bytedeco.javacpp.Loader;
import org.bytedeco.opencv.opencv_core.Mat;
import org.bytedeco.opencv.opencv_core.Size;

import java.awt.image.BufferedImage;

import static org.bytedeco.opencv.global.opencv_core.CV_8UC3;
import static org.bytedeco.opencv.global.opencv_imgproc.ADAPTIVE_THRESH_GAUSSIAN_C;
import static org.bytedeco.opencv.global.opencv_imgproc.COLOR_BGR2GRAY;
import static org.bytedeco.opencv.global.opencv_imgproc.MORPH_CLOSE;
import static org.bytedeco.opencv.global.opencv_imgproc.MORPH_RECT;
import static org.bytedeco.opencv.global.opencv_imgproc.THRESH_BINARY;
import static org.bytedeco.opencv.global.opencv_imgproc.adaptiveThreshold;
import static org.bytedeco.opencv.global.opencv_imgproc.createCLAHE;
import static org.bytedeco.opencv.global.opencv_imgproc.cvtColor;
import static org.bytedeco.opencv.global.opencv_imgproc.getStructuringElement;
import static org.bytedeco.opencv.global.opencv_imgproc.medianBlur;
import static org.bytedeco.opencv.global.opencv_imgproc.morphologyEx;

/**
 * OpenCV 验证码预处理（bytedeco javacpp 绑定，natives 在分类器 jar 内，离网可用）。
 *
 * <p>流水线：BGR→灰度 → 中值滤波去椒盐噪点 → 自适应高斯二值化（应对光照/背景渐变，
 * 优于全局 Otsu）→ 形态学闭运算修复断笔。输出黑字白底交给 Tesseract。
 *
 * <p>native 加载失败（缺分类器 jar / 平台不符）时 {@link #isAvailable()} 返回 false，
 * 调用方应回退纯 Java 预处理路径。
 */
@Slf4j
public final class OpenCvCaptchaPreprocessor {

    private static volatile boolean loadAttempted;
    private static volatile boolean available;

    private OpenCvCaptchaPreprocessor() {
    }

    public static boolean isAvailable() {
        if (!loadAttempted) {
            synchronized (OpenCvCaptchaPreprocessor.class) {
                if (!loadAttempted) {
                    loadAttempted = true;
                    try {
                        Loader.load(org.bytedeco.opencv.global.opencv_imgproc.class);
                        available = true;
                        log.info("[OCR] OpenCV natives 加载成功，启用 OpenCV 预处理");
                    } catch (Throwable e) {
                        available = false;
                        log.warn("[OCR] OpenCV natives 加载失败，回退纯 Java 预处理: {}", e.getMessage());
                    }
                }
            }
        }
        return available;
    }

    public static BufferedImage preprocess(BufferedImage src) {
        return adaptiveBinarize(src, 25, 10);
    }

    /**
     * CLAHE（限制对比度自适应直方图均衡）+ 自适应二值化：
     * 专治渐变背景/低对比彩色字符——先在局部块内拉齐对比度再二值化，
     * 全局 Otsu 与普通 adaptiveThreshold 都会被渐变背景的重叠灰度区间搞失效。
     */
    public static BufferedImage claheBinarize(BufferedImage src) {
        Mat bgr = toMat(src);
        try {
            Mat gray = new Mat();
            cvtColor(bgr, gray, COLOR_BGR2GRAY);
            try (org.bytedeco.opencv.opencv_imgproc.CLAHE clahe =
                         createCLAHE(2.0, new Size(8, 8))) {
                clahe.apply(gray, gray);
            }
            Mat binary = new Mat();
            adaptiveThreshold(gray, binary, 255, ADAPTIVE_THRESH_GAUSSIAN_C, THRESH_BINARY, 45, 13);
            try (Mat kernel = getStructuringElement(MORPH_RECT, new Size(3, 3))) {
                morphologyEx(binary, binary, MORPH_CLOSE, kernel);
            }
            return toBufferedImage(binary);
        } finally {
            bgr.close();
        }
    }

    /**
     * 自适应二值化（参数可调）：blockSize 越大越保守（保留大笔画），C 越大越激进（压背景）。
     * 多参数组合供上层"多方案识别+置信度择优"使用。
     */
    public static BufferedImage adaptiveBinarize(BufferedImage src, int blockSize, double c) {
        Mat bgr = toMat(src);
        try {
            Mat gray = new Mat();
            cvtColor(bgr, gray, COLOR_BGR2GRAY);
            medianBlur(gray, gray, 3);
            Mat binary = new Mat();
            adaptiveThreshold(gray, binary, 255, ADAPTIVE_THRESH_GAUSSIAN_C, THRESH_BINARY, blockSize, c);
            try (Mat kernel = getStructuringElement(MORPH_RECT, new Size(3, 3))) {
                morphologyEx(binary, binary, MORPH_CLOSE, kernel);
            }
            return toBufferedImage(binary);
        } finally {
            bgr.close();
        }
    }

    // ------------------------------------------------------------------
    // BufferedImage ↔ Mat 转换（无 imgcodecs 依赖，纯像素搬运）
    // ------------------------------------------------------------------

    private static Mat toMat(BufferedImage image) {
        BufferedImage rgb = ensureRgb(image);
        int w = rgb.getWidth();
        int h = rgb.getHeight();
        byte[] pixels = new byte[w * h * 3];
        int[] buffer = new int[w * h];
        rgb.getRaster().getDataElements(0, 0, w, h, buffer);
        for (int i = 0, j = 0; i < buffer.length; i++) {
            int rgbVal = buffer[i];
            pixels[j++] = (byte) (rgbVal & 0xFF);         // B
            pixels[j++] = (byte) ((rgbVal >> 8) & 0xFF);  // G
            pixels[j++] = (byte) ((rgbVal >> 16) & 0xFF); // R
        }
        return new Mat(h, w, CV_8UC3, new BytePointer(pixels));
    }

    private static BufferedImage toBufferedImage(Mat gray) {
        int w = gray.cols();
        int h = gray.rows();
        byte[] data = new byte[(int) gray.total() * gray.channels()];
        gray.data().get(data);
        BufferedImage output = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        int[] buffer = new int[w * h];
        for (int i = 0; i < buffer.length; i++) {
            int v = data[i] & 0xFF;
            buffer[i] = (v << 16) | (v << 8) | v;
        }
        output.getRaster().setDataElements(0, 0, w, h, buffer);
        return output;
    }

    private static BufferedImage ensureRgb(BufferedImage image) {
        if (image.getType() == BufferedImage.TYPE_INT_RGB) {
            return image;
        }
        BufferedImage rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = rgb.createGraphics();
        g.drawImage(image, 0, 0, null);
        g.dispose();
        return rgb;
    }
}
