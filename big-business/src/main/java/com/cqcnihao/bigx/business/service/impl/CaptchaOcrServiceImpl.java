package com.cqcnihao.bigx.business.service.impl;

import com.cqcnihao.bigx.business.service.CaptchaOcrService;
import com.cqcnihao.bigx.core.exception.BusinessException;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import net.sourceforge.tess4j.Word;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 离网 OCR 实现：tess4j 调用本机 Tesseract 动态库 + 本地 traineddata 语言包，
 * 识别全程无网络请求，符合离网部署要求。
 *
 * <p>验证码识别精度三板斧：
 * <ol>
 *   <li>放大 3 倍 —— LSTM 引擎对低分辨率字符识别率显著下降</li>
 *   <li>灰度 + Otsu 全局自适应二值化 —— 去除浅色干扰背景</li>
 *   <li>字符白名单 + 单行 PageSegMode —— 排除非预期字符输出</li>
 * </ol>
 */
@Slf4j
@Service
public class CaptchaOcrServiceImpl implements CaptchaOcrService {

    private static final int UPSCALE = 3;
    private static final int PAGE_SEG_SINGLE_LINE = 7;
    private static final int OCR_ENGINE_LSTM = 1;

    @Value("${big.ocr.tessdata-path:}")
    private String tessdataPath;

    @Value("${big.ocr.language:eng}")
    private String language;

    @Value("${big.ocr.char-whitelist:0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ}")
    private String charWhitelist;

    /** 预处理器选择：auto-优先 OpenCV 失败回退 Java；opencv-强制；java-纯 Java */
    @Value("${big.ocr.preprocessor:auto}")
    private String preprocessor;

    /** 验证码固定长度先验（0=不限）。已知位数时投票择优显著提升精度 */
    @Value("${big.ocr.expected-length:4}")
    private int expectedLength;

    private String resolvedDatapath;

    @PostConstruct
    void resolveDatapath() {
        for (String candidate : Arrays.asList(tessdataPath, System.getenv("TESSDATA_PREFIX"),
                System.getProperty("user.dir") + File.separator + "tessdata")) {
            if (candidate != null && !candidate.isBlank() && hasLanguageFile(candidate, language)) {
                resolvedDatapath = candidate;
                log.info("[OCR] tessdata 就绪: {} (language={})", resolvedDatapath, language);
                return;
            }
        }
        log.warn("[OCR] 未找到 {} 语言包，OCR 接口调用时将报错。" +
                "请将 {}.traineddata 放入 big.ocr.tessdata-path / TESSDATA_PREFIX / ./tessdata 之一",
                language, language);
    }

    @Override
    public String recognizeCaptcha(byte[] imageBytes) {
        BufferedImage src = read(imageBytes);
        BufferedImage scaled = upscale(src);
        List<String> results = buildPipelines(scaled).stream()
                .map(p -> {
                    try {
                        return clean(doOcr(p.image()));
                    } catch (Throwable e) {
                        // 单方案失败不拖垮整体（含 native 层 Error）
                        log.warn("[OCR] 预处理方案 {} 识别失败: {}", p.name(), e.getMessage());
                        return "";
                    }
                })
                .toList();
        // 多数投票：3 方案结果中取出现次数最多者；全部不同时取最长（信息量最大）
        // 计票：长度超先验的结果（干扰线端点被误识为边缘字符，真值夹在中间）
        // 拆成期望长度的滑窗子串计票；符合先验的结果整体计票（权重天然高于子串分票）
        Map<String, Long> votes = new java.util.LinkedHashMap<>();
        for (String s : results) {
            if (s.isEmpty()) {
                continue;
            }
            if (expectedLength > 0 && s.length() > expectedLength) {
                for (int i = 0; i + expectedLength <= s.length(); i++) {
                    votes.merge(s.substring(i, i + expectedLength), 1L, Long::sum);
                }
            } else {
                votes.merge(s, 1L, Long::sum);
            }
        }
        String best = votes.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("");
        if (best.isEmpty()) {
            throw new BusinessException("500", "OCR 识别失败: 所有预处理方案均无有效输出");
        }
        log.debug("[OCR] 多方案结果: {} → {}", results, best);
        return best;
    }

    @Override
    public String recognizeText(byte[] imageBytes) {
        return clean(doOcr(read(imageBytes)));
    }

    // ------------------------------------------------------------------
    // 多方案识别：不同背景/字形适配不同二值化参数，多数投票定结果。
    // 注意：不可用 getWords() 做置信度——PSM 单行模式下会触发 Tesseract native
    // 断言崩溃（resultiterator.cpp:495，forked JVM 直接挂掉）
    // ------------------------------------------------------------------

    private record Pipeline(String name, BufferedImage image) {
    }

    private List<Pipeline> buildPipelines(BufferedImage scaled) {
        List<Pipeline> pipelines = new ArrayList<>();
        boolean useJava = "java".equalsIgnoreCase(preprocessor);
        boolean useOpenCv = "opencv".equalsIgnoreCase(preprocessor);
        if ("auto".equalsIgnoreCase(preprocessor)) {
            useJava = true;
            useOpenCv = OpenCvCaptchaPreprocessor.isAvailable();
        }
        // 仅灰度：LSTM 对灰度图容忍性好，浅干扰场景下激进二值化反而会抹掉笔画
        pipelines.add(new Pipeline("gray", toGrayImage(scaled)));
        if (useOpenCv) {
            // 放大 3 倍后字符高约 100px，blockSize 必须随比例放大（约 75/45），
            // 否则窗口远小于笔画宽度，自适应阈值局部失真导致输出为空
            pipelines.add(new Pipeline("adaptive-75-21", OpenCvCaptchaPreprocessor.adaptiveBinarize(scaled, 75, 21)));
            pipelines.add(new Pipeline("adaptive-45-13", OpenCvCaptchaPreprocessor.adaptiveBinarize(scaled, 45, 13)));
            // CLAHE 对比度增强：专治渐变背景上的低对比彩色字符
            pipelines.add(new Pipeline("clahe", OpenCvCaptchaPreprocessor.claheBinarize(scaled)));
        }
        if (useJava || pipelines.isEmpty()) {
            pipelines.add(new Pipeline("otsu", binarize(toGray(scaled))));
        }
        return pipelines;
    }

    /** 灰度化 BufferedImage（保留细节，不二值化）。 */
    private BufferedImage toGrayImage(BufferedImage src) {
        BufferedImage gray = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < src.getHeight(); y++) {
            for (int x = 0; x < src.getWidth(); x++) {
                int rgb = src.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                int v = (r * 299 + g * 587 + b * 114) / 1000;
                gray.setRGB(x, y, (v << 16) | (v << 8) | v);
            }
        }
        return gray;
    }

    private Tesseract newTesseract() {
        if (resolvedDatapath == null) {
            throw new BusinessException("500", "OCR 语言包未就绪：请离线下载 traineddata 并配置 big.ocr.tessdata-path");
        }
        // 语言文件缺失时 tess4j 4.5.1 不会抛异常，而是继续调用 native 导致
        // "Invalid memory access" 进程级崩溃——必须在进入 native 前拦截
        if (!hasLanguageFile(resolvedDatapath, language)) {
            throw new BusinessException("500", "OCR 语言包缺失: " + resolvedDatapath
                    + " 下没有 " + language + ".traineddata");
        }
        Tesseract tesseract = new Tesseract();
        tesseract.setDatapath(resolvedDatapath);
        tesseract.setLanguage(language);
        tesseract.setOcrEngineMode(OCR_ENGINE_LSTM);
        tesseract.setPageSegMode(PAGE_SEG_SINGLE_LINE);
        // 显式指定 DPI：验证码截图通常无 DPI 元数据（触发 "Invalid resolution 0 dpi" 警告），
        // LSTM 引擎按错误的 70dpi 处理会明显拉低识别率，这里统一按 300dpi 语义告知
        tesseract.setTessVariable("user_defined_dpi", "300");
        tesseract.setTessVariable("tessedit_char_whitelist", charWhitelist);
        return tesseract;
    }

    private synchronized String doOcr(BufferedImage image) {
        Tesseract tesseract = newTesseract();
        try {
            return tesseract.doOCR(image);
        } catch (TesseractException e) {
            log.warn("[OCR] 识别失败: {}", e.getMessage());
            throw new BusinessException("500", "OCR 识别失败: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // 图像预处理：放大 → 灰度 → Otsu 二值化
    // ------------------------------------------------------------------

    private BufferedImage read(byte[] imageBytes) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(imageBytes));
            if (image == null) {
                throw new BusinessException("400", "不支持的图片格式");
            }
            return image;
        } catch (IOException e) {
            throw new BusinessException("400", "图片读取失败: " + e.getMessage());
        }
    }


    private BufferedImage upscale(BufferedImage src) {
        BufferedImage scaled = new BufferedImage(src.getWidth() * UPSCALE, src.getHeight() * UPSCALE,
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, scaled.getWidth(), scaled.getHeight(), null);
        g.dispose();
        return scaled;
    }

    private int[][] toGray(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        int[][] gray = new int[h][w];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = image.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                gray[y][x] = (r * 299 + g * 587 + b * 114) / 1000;
            }
        }
        return gray;
    }

    /** Otsu 全局自适应阈值二值化，输出黑字白底。 */
    private BufferedImage binarize(int[][] gray) {
        int h = gray.length;
        int w = gray[0].length;
        int[] histogram = new int[256];
        for (int[] row : gray) {
            for (int v : row) {
                histogram[v]++;
            }
        }
        int total = w * h;
        float sum = 0;
        for (int i = 0; i < 256; i++) {
            sum += i * histogram[i];
        }
        float sumB = 0;
        int wB = 0;
        float maxVariance = -1;
        int threshold = 128;
        for (int i = 0; i < 256; i++) {
            wB += histogram[i];
            if (wB == 0) {
                continue;
            }
            int wF = total - wB;
            if (wF == 0) {
                break;
            }
            sumB += i * histogram[i];
            float mB = sumB / wB;
            float mF = (sum - sumB) / wF;
            float variance = (float) wB * wF * (mB - mF) * (mB - mF);
            if (variance > maxVariance) {
                maxVariance = variance;
                threshold = i;
            }
        }
        BufferedImage output = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                output.setRGB(x, y, gray[y][x] > threshold ? 0xFFFFFF : 0x000000);
            }
        }
        return output;
    }

    /** 按白名单过滤噪声字符，去掉换行与多余空白。 */
    private String clean(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (char c : raw.toCharArray()) {
            if (charWhitelist.indexOf(c) >= 0) {
                sb.append(c);
            }
        }
        // 保留原始大小写：验证码大小写敏感场景（LLRL≠llrl）强制小写等于引入错误
        return sb.toString().trim();
    }

    private boolean hasLanguageFile(String dir, String lang) {
        return new File(dir, lang + ".traineddata").isFile();
    }
}
