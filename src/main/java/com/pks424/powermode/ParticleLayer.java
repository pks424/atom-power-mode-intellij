package com.pks424.powermode;

import com.intellij.ui.scale.JBUIScale;

import javax.swing.JComponent;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/** 편집기 위에 겹치는 투명한 층. 커서에서 튀는 네모 파티클을 그린다. 수치는 VS Code판 기본값과 같다 */
final class ParticleLayer extends JComponent {
    private static final int COUNT = 12, MAX = 500;
    private static final double SIZE = 3.5, GRAVITY = 0.12, FADE = 0.94, STEP_MS = 1000.0 / 60;

    private static final class Particle {
        double x, y, vx, vy, size, alpha = 1;
        Color color;
    }

    private final List<Particle> particles = new ArrayList<>();
    private Rectangle painted;      // 지난 프레임에 그린 자리(지워야 할 곳)
    private double hue, clock;

    /** 마우스는 아래 편집기로 그대로 지나가게 한다 */
    @Override
    public boolean contains(int x, int y) { return false; }

    void burst(double x, double y, double now) {
        if (particles.isEmpty()) clock = now;
        hue = (hue + 17) % 360;
        int count = (int) Math.max(1, Math.round(COUNT * (0.5 + Math.random())));
        double k = JBUIScale.scale(1f);
        for (int i = 0; i < count; i++) {
            if (particles.size() >= MAX) particles.remove(0);
            Particle p = new Particle();
            p.x = x;
            p.y = y;
            p.vx = (Math.random() < 0.5 ? -1 : 1) * (0.6 + Math.random() * 2.2) * k;
            p.vy = -(1.2 + Math.random() * 2.6) * k;
            p.size = SIZE * (0.6 + Math.random() * 0.8) * k;
            p.color = hsl(hue + Math.random() * 360, 0.9, 0.62);
            particles.add(p);
        }
    }

    /** 흐른 시간만큼 움직이고 다시 그릴 자리를 알린다. 남은 파티클이 없으면 false */
    boolean step(double now) {
        if (particles.isEmpty() && painted == null) return false;
        double gravity = GRAVITY * JBUIScale.scale(1f);
        for (int n = 0; clock + STEP_MS <= now; clock += STEP_MS) {
            if (++n > 6) {   // 화면이 잠깐 멈췄으면 밀린 만큼 다 따라잡지 않는다
                clock = now;
                break;
            }
            for (Particle p : particles) {
                p.vy += gravity;
                p.x += p.vx;
                p.y += p.vy;
                p.alpha *= FADE;
            }
        }
        particles.removeIf(p -> p.alpha < 0.04 || p.y > getHeight());
        Rectangle now2 = null;
        for (Particle p : particles) {
            int s = (int) Math.ceil(p.size) + 2;
            Rectangle r = new Rectangle((int) (p.x - s / 2.0) - 1, (int) (p.y - s / 2.0) - 1, s + 2, s + 2);
            if (now2 == null) now2 = r; else now2.add(r);
        }
        if (painted != null) repaint(painted);
        if (now2 != null) repaint(now2);
        painted = now2;
        return painted != null;
    }

    void clear() {
        particles.clear();
        painted = null;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        for (Particle p : particles) {
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) p.alpha));
            g.setColor(p.color);
            int s = (int) Math.max(1, Math.round(p.size));
            g.fillRect((int) Math.round(p.x - p.size / 2), (int) Math.round(p.y - p.size / 2), s, s);
        }
        g.dispose();
    }

    /** CSS 의 hsl() 과 같은 색. h 는 도(360 을 넘어도 됨), s·l 은 0~1 */
    static Color hsl(double h, double s, double l) {
        double v = l + s * Math.min(l, 1 - l);
        return Color.getHSBColor((float) (h % 360 / 360), (float) (v == 0 ? 0 : 2 * (1 - l / v)), (float) v);
    }
}
