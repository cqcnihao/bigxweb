package com.cqcnihao.bigx.business.service.impl;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.QuadCurve2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;

/**
 * 生成 10 张彩色验证码训练样例到 ocr-samples/（文件名含真值：sampleN_xxxx.png）。
 *
 * <p>面向 LSTM finetune 的起步训练集，全部为彩色风格（真实彩色验证码分布）：
 * <ul>
 *   <li>背景：彩色线性渐变与浅彩纯底交替</li>
 *   <li>字符：4 位逐字符从调色板独立取色，基线随机浮动</li>
 *   <li>干扰：彩色贝塞尔曲线 1~3 条 + 彩色椒盐噪点</li>
 *   <li>形变：±5° 旋转</li>
 *   <li>每张独立固定 seed（2000+i），重跑产物可复现（训练真值不能漂移）；
 *       字符集排除 0O/l1/2Z 等易混淆对，避免人工标注噪声标签</li>
 *   <li>生成前清空目录，防止旧样例混留导致真值错乱</li>
 * </ul>
 */
class GenerateSampleCaptchasTest {

    private static final String DIR = "ocr-samples";
    private static final int COUNT = 60;
    private static final String CHARS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz";

    /** 高饱和字符调色板，与浅彩背景保持强对比 */
    private static final Color[] CHAR_COLORS = {
            new Color(180, 20, 20),    // 红
            new Color(20, 40, 180),    // 蓝
            new Color(10, 120, 30),    // 绿
            new Color(120, 20, 160),   // 紫
            new Color(200, 90, 10),    // 橙
            new Color(10, 110, 130),   // 青
            new Color(150, 80, 20)     // 棕
    };
    private static final Color[] LINE_COLORS = {
            new Color(220, 60, 60), new Color(60, 90, 220), new Color(60, 180, 80),
            new Color(180, 60, 200), new Color(230, 140, 40)
    };

    @Test
    void generateSamples() throws Exception {
        File dir = new File(DIR);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("无法创建样例目录 " + dir.getAbsolutePath());
        }
        File[] stale = dir.listFiles((d, n) -> n.endsWith(".png"));
        if (stale != null) {
            for (File f : stale) {
                if (!f.delete()) {
                    throw new IllegalStateException("旧样例删除失败: " + f.getAbsolutePath());
                }
            }
        }
        for (int i = 1; i <= COUNT; i++) {
            Random random = new Random(2000L + i);
            String text = randomText(random);
            BufferedImage image = render(text, random);
            File out = new File(dir, "sample" + i + "_" + text + ".png");
            ImageIO.write(image, "png", out);
            System.out.println("[SAMPLE] " + out.getName());
        }
    }

    private String randomText(Random random) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            sb.append(CHARS.charAt(random.nextInt(CHARS.length())));
        }
        return sb.toString();
    }

    private BufferedImage render(String text, Random random) {
        BufferedImage image = new BufferedImage(200, 60, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        paintColorBackground(g, random);
        paintColorNoise(g, random);
        paintColorLines(g, random, 1 + random.nextInt(3));
        drawColoredChars(g, text, random);

        g.dispose();
        return applyRotation(image, random);
    }

    /** 背景：彩色线性渐变或浅彩纯底 */
    private void paintColorBackground(Graphics2D g, Random random) {
        if (random.nextBoolean()) {
            Color from = LINE_COLORS[random.nextInt(LINE_COLORS.length)];
            Color to = LINE_COLORS[random.nextInt(LINE_COLORS.length)];
            for (int x = 0; x < 200; x++) {
                g.setColor(mix(from, to, x / 199f));
                g.drawLine(x, 0, x, 60);
            }
        } else {
            Color base = LINE_COLORS[random.nextInt(LINE_COLORS.length)];
            g.setColor(new Color(
                    Math.min(255, base.getRed() + 150),
                    Math.min(255, base.getGreen() + 150),
                    Math.min(255, base.getBlue() + 150)));
            g.fillRect(0, 0, 200, 60);
        }
    }

    private void paintColorNoise(Graphics2D g, Random random) {
        int dots = random.nextInt(300);
        for (int i = 0; i < dots; i++) {
            g.setColor(LINE_COLORS[random.nextInt(LINE_COLORS.length)]);
            g.fillRect(random.nextInt(200), random.nextInt(60), 1, 1);
        }
    }

    private void paintColorLines(Graphics2D g, Random random, int count) {
        for (int i = 0; i < count; i++) {
            g.setColor(LINE_COLORS[random.nextInt(LINE_COLORS.length)]);
            g.setStroke(new BasicStroke(1.2f + random.nextFloat() * 0.8f));
            int y1 = random.nextInt(60);
            int y2 = random.nextInt(60);
            g.draw(new QuadCurve2D.Float(0, y1, 100, (y1 + y2) / 2, 200, y2));
        }
    }

    /** 逐字符独立取色 + 基线随机浮动：模拟"逐字符变色"验证码 */
    private void drawColoredChars(Graphics2D g, String text, Random random) {
        g.setFont(new Font("Arial", Font.BOLD, 34));
        int x = 30 + random.nextInt(12);
        for (char c : text.toCharArray()) {
            g.setColor(CHAR_COLORS[random.nextInt(CHAR_COLORS.length)]);
            g.drawString(String.valueOf(c), x, 44 + random.nextInt(9) - 4);
            x += 34;
        }
    }

    private BufferedImage applyRotation(BufferedImage src, Random random) {
        double angle = (random.nextInt(11) - 5) * Math.PI / 180.0;
        BufferedImage out = new BufferedImage(200, 60, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.rotate(angle, 100, 30);
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    private Color mix(Color a, Color b, float t) {
        return new Color(
                Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }
}
