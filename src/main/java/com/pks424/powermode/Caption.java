package com.pks424.powermode;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.font.FontRenderContext;
import java.awt.font.TextAttribute;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 잠깐 나왔다 사라지는 글씨 연출 하나: 감탄사 · 콤보 고비 · 저장 도장. 크기·시간·움직임은 VS Code판과 같다.
 * 좌표는 파티클과 같이 화면 배율을 뺀 값이고, area 는 그림이 벗어나지 않는 범위(다시 그릴 자리)다.
 */
record Caption(double start, double ms, Rectangle area, Painter painter) {
    /** p 는 진행 정도 0→1. 끝으로 갈수록 느려진다 */
    interface Painter { void paint(Graphics2D g, double p); }

    private static final Color STAMP = new Color(0xff4d4d);
    private static final Map<String, Map<String, List<String>>> WORDS = load();   // 말투 → 언어 → 문구

    private static Map<String, Map<String, List<String>>> load() {
        try (Reader in = new InputStreamReader(Caption.class.getResourceAsStream("/exclamations.json"), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(in, new TypeToken<Map<String, Map<String, List<String>>>>() {}.getType());
        } catch (IOException e) {
            throw new IllegalStateException("exclamations.json 을 읽지 못했다", e);
        }
    }

    /** 설정한 말투·언어의 감탄사 하나. mixed 는 네 언어를 섞는다 */
    static String word(String style, String language) {
        Map<String, List<String>> set = WORDS.getOrDefault(style, WORDS.get("hype"));
        List<String> words = language.equals("mixed") ? set.values().stream().flatMap(List::stream).toList()
                : set.getOrDefault(language, set.get("en"));
        return words.get((int) (Math.random() * words.size()));
    }

    boolean isOver(double now) { return now - start >= ms; }

    void paint(Graphics2D g, double now) { painter.paint(g, Math.sin(Math.max(0, Math.min(1, (now - start) / ms)) * Math.PI / 2)); }

    // ---------- 연출 ----------
    /** 감탄사: 커서 오른쪽 위에서 떠오르며 사라진다. (x, y) 는 커서 위 끝, width 는 층의 폭(글씨가 밖으로 나가지 않게) */
    static Caption exclaim(String word, Color color, double x, double y, double width, double now) {
        Font font = font(20);
        double w = width(word, font), cx = Math.max(w / 2, Math.min(x + 12 + w / 2, width - w / 2 - 8)), cy = y + 4;
        return new Caption(now, 900, around(cx, cy - 35, w / 2 + 24, 65), (g, p) -> {
            fade(g, 1 - p);
            g.translate(cx, cy - 70 * p);
            g.rotate(Math.toRadians(-4 + 8 * p));
            Effects.paintGlowing(g, word, font, color, 8);
        });
    }

    /** 큰 고비 연출의 테두리 번쩍임 */
    static Caption flash(Color color, int width, int height, double now) {
        return new Caption(now, 700, new Rectangle(width, height), (g, p) -> {
            fade(g, 1 - p);
            for (int d = 0; d < 42; d += 2) {   // 안쪽으로 갈수록 옅어지는 네모 띠
                g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), (int) (230 * Math.pow(1 - d / 42.0, 2))));
                g.fill(new Rectangle2D.Double(d, d, width - 2 * d, 2));
                g.fill(new Rectangle2D.Double(d, height - d - 2, width - 2 * d, 2));
                g.fill(new Rectangle2D.Double(d, d + 2, 2, height - 2 * d - 4));
                g.fill(new Rectangle2D.Double(width - d - 2, d + 2, 2, height - 2 * d - 4));
            }
        });
    }

    /** 큰 고비 연출의 글씨: 화면 가운데에 "100 COMBO!" 와 감탄사(없으면 "") */
    static Caption big(int combo, String word, Color color, int width, int height, double now) {
        String text = combo + " COMBO!";
        Font font = font(64), small = font(32);
        double half = Math.max(width(text, font), width(word, small)) * 0.6 + 40;
        return new Caption(now, 1400, around(width / 2.0, height * 0.4, half, 110), (g, p) -> {
            fade(g, frames(p, 0, 0, .2, 1, .7, 1, 1, 0));
            g.translate(width / 2.0, height * 0.4 - frames(p, 0, 0, .7, 0, 1, 11));
            double scale = frames(p, 0, .3, .2, 1.15, .7, 1, 1, 1.05);
            g.scale(scale, scale);
            at(g, 0, word.isEmpty() ? 0 : -19, text, font, color, 18);
            at(g, 0, 37, word, small, color, 18);
        });
    }

    /** 작은 고비 연출: (right, top) 을 오른쪽 위 모서리로 삼아 옆에서 미끄러져 들어온다 */
    static Caption subtle(int combo, String word, Color color, double right, double top, double now) {
        String text = combo + " COMBO!";
        Font font = font(24), small = font(14);
        double w = width(text, font), ww = width(word, small), half = Math.max(w, ww) / 2 + 20;
        return new Caption(now, 800, around(right - half + 20, top + 20, half + 20, 50), (g, p) -> {
            fade(g, frames(p, 0, 0, .2, 1, .75, 1, 1, 0));
            g.translate(right + frames(p, 0, 20, .2, 0, 1, 0), top - frames(p, 0, 0, .75, 0, 1, 10));
            at(g, -w / 2, 14, text, font, color, 8);
            at(g, -ww / 2, 37, word, small, color, 8);
        });
    }

    /** 저장 도장: (x, y) 를 가운데로 쾅 찍힌다 */
    static Caption stamp(double x, double y, double now) {
        Font font = font(48).deriveFont(Map.of(TextAttribute.POSTURE, TextAttribute.POSTURE_REGULAR, TextAttribute.TRACKING, 4 / 48f));
        double w = width("SAVED!", font) + 41, h = 69;
        return new Caption(now, 1100, around(x, y, w * 1.7, w), (g, p) -> {
            fade(g, frames(p, 0, 0, .15, 1, .75, 1, 1, 0));
            g.translate(x, y);
            g.rotate(Math.toRadians(-12));
            double scale = frames(p, 0, 3, .15, .95, .75, 1, 1, 1);
            g.scale(scale, scale);
            RoundRectangle2D box = new RoundRectangle2D.Double(-w / 2, -h / 2, w, h, 20, 20);
            g.setColor(Effects.alpha(STAMP, 0.12));
            for (double line : new double[]{18, 12, 8}) {
                g.setStroke(Effects.round(line));
                g.draw(box);
            }
            g.setColor(STAMP);
            g.setStroke(Effects.round(5));
            g.draw(box);
            at(g, 0, 0, "SAVED!", font, STAMP, 10);
        });
    }

    // ---------- 도우미 ----------
    /** (x, y) 를 가운데로 글씨를 그린다 */
    private static void at(Graphics2D g0, double x, double y, String text, Font font, Color color, double glow) {
        if (text.isEmpty()) return;
        Graphics2D g = (Graphics2D) g0.create();
        g.translate(x, y);
        Effects.paintGlowing(g, text, font, color, glow);
        g.dispose();
    }

    private static Font font(double size) { return Effects.font(Font.BOLD | Font.ITALIC, size); }

    private static double width(String text, Font font) { return font.getStringBounds(text, new FontRenderContext(null, true, true)).getWidth(); }

    private static Rectangle around(double x, double y, double halfW, double halfH) {
        return new Rectangle2D.Double(x - halfW, y - halfH, 2 * halfW, 2 * halfH).getBounds();
    }

    private static void fade(Graphics2D g, double alpha) {
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) alpha));
    }

    /** 키프레임 사이를 직선으로 잇는다. points 는 진행 정도, 값, 진행 정도, 값 … */
    private static double frames(double p, double... points) {
        int i = 2;
        while (i < points.length - 2 && p > points[i]) i += 2;
        return points[i - 1] + (points[i + 1] - points[i - 1]) * (p - points[i - 2]) / (points[i] - points[i - 2]);
    }
}
