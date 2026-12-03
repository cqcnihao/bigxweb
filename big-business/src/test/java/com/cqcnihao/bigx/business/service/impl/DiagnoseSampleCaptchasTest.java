package com.cqcnihao.bigx.business.service.impl;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 样例验证码识别精度诊断：读取 ocr-samples/ 下样例（真值在文件名中），
 * 输出各预处理方案的识别文本与置信度明细（stdout 查看）。
 */
class DiagnoseSampleCaptchasTest {

    /** 抽样上限：全量诊断耗时 = 张数 × ~2.5s，扩量后只抽头部样本快速评估 */
    private static final int MAX_SAMPLES = 12;

    @Test
    void diagnoseSamples() throws Exception {
        CaptchaOcrServiceImpl service = new CaptchaOcrServiceImpl();
        ReflectionTestUtils.setField(service, "tessdataPath", "");
        ReflectionTestUtils.setField(service, "language", "eng_best");
        ReflectionTestUtils.setField(service, "charWhitelist",
                "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ");
        ReflectionTestUtils.setField(service, "preprocessor", "auto");
        ReflectionTestUtils.setField(service, "expectedLength", 4);
        ReflectionTestUtils.invokeMethod(service, "resolveDatapath");

        File dir = new File("ocr-samples");
        File[] all = dir.listFiles((d, n) -> n.endsWith(".png"));
        assertTrue(all != null && all.length > 0, "请先运行 GenerateSampleCaptchasTest 生成样例");
        java.util.Arrays.sort(all);
        File[] files = java.util.Arrays.copyOf(all, Math.min(MAX_SAMPLES, all.length));

        int hit = 0;
        for (File file : files) {
            String truth = file.getName().replaceAll("sample\\d+_", "").replace(".png", "");
            BufferedImage image = ImageIO.read(file);

            // 各方案明细（投票制下直接看各方案 doOCR 输出）
            BufferedImage scaled = ReflectionTestUtils.invokeMethod(service, "upscale", (Object) image);
            List<?> pipelines = ReflectionTestUtils.invokeMethod(service, "buildPipelines", (Object) scaled);
            StringBuilder detail = new StringBuilder();
            for (Object p : pipelines) {
                Object name = ReflectionTestUtils.getField(p, "name");
                Object img = ReflectionTestUtils.getField(p, "image");
                try {
                    String text = ReflectionTestUtils.invokeMethod(service, "doOcr", (Object) img);
                    detail.append(name).append("=[").append(text == null ? "" : text.trim())
                            .append("] ");
                } catch (Throwable e) {
                    detail.append(name).append("=[ERR ").append(e.getMessage()).append("] ");
                }
            }
            // 单张全空不中断整体，统计计入 MISS
            String result;
            try {
                result = service.recognizeCaptcha(java.nio.file.Files.readAllBytes(file.toPath()));
            } catch (Exception e) {
                result = "<" + e.getMessage() + ">";
            }
            boolean ok = result.equalsIgnoreCase(truth);
            if (ok) {
                hit++;
            }
            System.out.printf("[DIAG] %s truth=%s result=%s %s%n%s%n",
                    ok ? "PASS" : "MISS", truth, result, ok ? "" : "<<<", detail);
        }
        System.out.printf("[DIAG] 命中率 %d/%d%n", hit, files.length);
    }

    /**
     * 评估集基线：只跑 sample49~60（与训练集隔离的 12 张，seed 2049~2060），
     * 严格大小写比对——与 tools/ocr-train/4-eval.ps1 同口径，
     * 形成 finetune 前后的直接对比基线。训练后把 language 切到 eng_color 复跑本用例。
     */
    @Test
    void diagnoseEvalSetBaseline() throws Exception {
        CaptchaOcrServiceImpl service = new CaptchaOcrServiceImpl();
        ReflectionTestUtils.setField(service, "tessdataPath", "");
        ReflectionTestUtils.setField(service, "language", "eng_best");
        ReflectionTestUtils.setField(service, "charWhitelist",
                "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ");
        ReflectionTestUtils.setField(service, "preprocessor", "auto");
        ReflectionTestUtils.setField(service, "expectedLength", 4);
        ReflectionTestUtils.invokeMethod(service, "resolveDatapath");

        File dir = new File("ocr-samples");
        File[] files = dir.listFiles((d, n) -> n.matches("sample(4[9]|5\\d|60)_.*\\.png"));
        assertTrue(files != null && files.length == 12,
                "评估集应为 12 张（sample49~60），实际 " + (files == null ? 0 : files.length));
        java.util.Arrays.sort(files);

        int hit = 0;
        for (File file : files) {
            String truth = file.getName().replaceAll("sample\\d+_", "").replace(".png", "");
            String result;
            try {
                result = service.recognizeCaptcha(java.nio.file.Files.readAllBytes(file.toPath()));
            } catch (Exception e) {
                result = "<" + e.getMessage() + ">";
            }
            boolean ok = result.equals(truth); // 严格大小写，与 4-eval.ps1 同口径
            if (ok) {
                hit++;
            }
            System.out.printf("[EVAL-BASE] %s truth=%s result=%s%n",
                    ok ? "PASS" : "MISS", truth, result);
        }
        System.out.printf("[EVAL-BASE] 评估集命中率 %d/12%n", hit);
    }
}
