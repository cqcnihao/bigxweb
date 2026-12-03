package com.cqcnihao.bigx.business.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.cqcnihao.bigx.business.service.CaptchaOcrService;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;


/**
 * 离网 OCR 演示接口：验证码 / 单行文本识别（Tesseract 本地识别，无外网请求）。
 */
@Tag(name = "OCR 离网识别", description = "Tesseract 本地 OCR：验证码与单行文本识别")
@RestController
@RequestMapping("/ocr")
@RequiredArgsConstructor
@SaCheckLogin
@Slf4j
public class OcrController extends BaseController {

    private final CaptchaOcrService captchaOcrService;

    @Operation(summary = "验证码识别",
            description = "上传验证码图片，返回识别文本。离网可用：需本地 tessdata 语言包")
    @PostMapping("/captcha")
    public Result<String> captcha(@RequestParam("file") MultipartFile file) throws IOException {
        String text = captchaOcrService.recognizeCaptcha(file.getBytes());
        log.info("识别到的验证码文本：{}", text);
        return Result.success(text);
    }

    @Operation(summary = "单行文本识别", description = "上传图片，返回识别文本（验证码级预处理不启用）")
    @PostMapping("/text")
    public Result<String> text(@RequestParam("file") MultipartFile file) throws IOException {
        String text = captchaOcrService.recognizeText(file.getBytes());
        return Result.success(text);
    }
}
