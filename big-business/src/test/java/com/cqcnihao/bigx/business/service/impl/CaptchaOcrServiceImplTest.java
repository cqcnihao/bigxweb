package com.cqcnihao.bigx.business.service.impl;

import com.cqcnihao.bigx.core.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.test.util.ReflectionTestUtils;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 离网 OCR 验证码识别测试。
 *
 * <p>端到端用例（native + tessdata 语言包）以 assumeTrue 守卫：
 * 未放置 traineddata 时自动跳过而非失败，保证 CI 无语言包也能全绿。
 * 放置方式见 {@link CaptchaOcrService} 类注释。
 */
class CaptchaOcrServiceImplTest {

    private CaptchaOcrServiceImpl newService() {
        CaptchaOcrServiceImpl service = new CaptchaOcrServiceImpl();
        ReflectionTestUtils.setField(service, "tessdataPath", "");
        // 与生产配置一致：tessdata_best 高精度模型
        ReflectionTestUtils.setField(service, "language", "eng_best");
        ReflectionTestUtils.setField(service, "charWhitelist",
                "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ");
        ReflectionTestUtils.setField(service, "preprocessor", "auto");
        ReflectionTestUtils.invokeMethod(service, "resolveDatapath");
        return service;
    }

    private static boolean tessdataReady() {
        File dir = new File("tessdata");
        if (dir.isDirectory()) {
            File[] files = dir.listFiles((f, n) -> n.toLowerCase().endsWith(".traineddata"));
            if (files != null && files.length > 0) {
                return true;
            }
        }
        String env = System.getenv("TESSDATA_PREFIX");
        return env != null && new File(env).isDirectory();
    }

    private byte[] renderCaptcha(String text) throws IOException {
        BufferedImage image = new BufferedImage(200, 60, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 200, 60);
        g.setColor(Color.BLACK);
        g.setFont(new Font("Arial", Font.BOLD, 36));
        g.drawString(text, 30, 45);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    @Test
    void recognizeCaptcha_shouldThrowWhenTessdataMissing() throws IOException {
        assumeTrue(!tessdataReady(), "tessdata 已就位，跳过缺失场景用例");
        CaptchaOcrServiceImpl service = newService();

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.recognizeCaptcha(renderCaptcha("1234")));

        assertEquals("500", ex.getCode());
        assertTrue(ex.getMessage().contains("语言包"), "应提示 tessdata 未就绪");
    }

    @Test
    @EnabledIf(value = "tessdataReady", disabledReason = "未放置 tessdata 语言包，端到端用例跳过")
    void recognizeCaptcha_shouldRecognizeDigits() throws IOException {
        CaptchaOcrServiceImpl service = newService();

        String result = assertDoesNotThrow(() -> service.recognizeCaptcha(renderCaptcha("1234")));

        assertNotNull(result);
        assertTrue(result.contains("1234"), "白底黑字大号数字应被识别，实际: " + result);
    }

    /** 诊断用例：对比两条预处理路径对重复大写字母的识别输出，stdout 查看结果 */
    @Test
    @EnabledIf(value = "tessdataReady", disabledReason = "未放置 tessdata 语言包")
    void diagnose_pathsOnRepeatedUppercase() throws IOException {
        byte[] img = renderCaptcha("LLRL");
        CaptchaOcrServiceImpl opencv = newService();
        ReflectionTestUtils.setField(opencv, "preprocessor", "opencv");
        CaptchaOcrServiceImpl javaPath = newService();
        ReflectionTestUtils.setField(javaPath, "preprocessor", "java");

        System.out.println("[DIAG] LLRL opencv = [" + opencv.recognizeCaptcha(img) + "]");
        System.out.println("[DIAG] LLRL java   = [" + javaPath.recognizeCaptcha(img) + "]");
    }

    @Test
    void openCvPreprocessor_shouldKeepDimensionsWhenAvailable() {
        assumeTrue(OpenCvCaptchaPreprocessor.isAvailable(),
                "OpenCV natives 不可用（缺分类器 jar 或平台不符），跳过");

        BufferedImage src = new BufferedImage(120, 40, BufferedImage.TYPE_INT_RGB);

        BufferedImage processed = assertDoesNotThrow(() -> OpenCvCaptchaPreprocessor.preprocess(src));

        assertEquals(src.getWidth(), processed.getWidth());
        assertEquals(src.getHeight(), processed.getHeight());
    }

    @Test
    void preprocessor_auto_shouldFallBackToJavaWhenOpenCVUnavailable() throws IOException {
        assumeTrue(!OpenCvCaptchaPreprocessor.isAvailable(), "OpenCV 可用时回退路径不触发，跳过");
        CaptchaOcrServiceImpl service = newService();

        // 纯 Java 预处理路径不应抛异常（tessdata 缺失时统一在 doOcr 报语言包错误）
        assertDoesNotThrow(() -> {
            try {
                service.recognizeCaptcha(renderCaptcha("8888"));
            } catch (BusinessException e) {
                // 语言包缺失属预期，此处仅验证预处理路径未抛出其他异常
                assertTrue(e.getMessage().contains("语言包"));
            }
        });
    }
}
