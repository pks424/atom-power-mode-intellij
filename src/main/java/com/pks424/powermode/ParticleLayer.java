package com.pks424.powermode;

import com.intellij.ui.scale.JBUIScale;

import javax.swing.JComponent;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** 편집기 위에 겹치는 투명한 층. 커서에서 튀는 입자를 만들고 움직이고 그린다. 글씨 연출(Caption)도 여기에 얹는다. */
final class ParticleLayer extends JComponent {
    /** 튀는 방식: 보통 · Enter 폭죽 · Backspace 빨려 들기 */
    enum Kind {
        NORMAL, BIG, SUCK;

        static Kind of(String key, boolean keyEffects) {
            return !keyEffects ? NORMAL : key.equals("Enter") ? BIG : key.equals("Backspace") ? SUCK : NORMAL;
        }
    }

    private static final double STEP_MS = 1000.0 / 60;

    private final List<Particle> particles = new ArrayList<>();
    private final List<Caption> captions = new ArrayList<>();
    private Rectangle painted;      // 지난 프레임에 그린 자리(지워야 할 곳)
    private double hue, clock, now;
    private int max;                // 동시에 떠 있을 수 있는 입자 수

    /** 마우스는 아래 편집기로 그대로 지나가게 한다 */
    @Override
    public boolean contains(int x, int y) { return false; }

    /**
     * 입자를 튀긴다. (px, py) 는 이 층 안의 좌표.
     * text 는 방금 친 글자(없으면 null), color 가 null 이면 무지개색, pictures 는 「내 그림」 모양일 때 쓸 그림들
     */
    void burst(double px, double py, PowerModeSettings s, Kind kind, String text, Color color, List<BufferedImage> pictures, double now) {
        if (particles.isEmpty()) clock = now;
        max = s.maxParticles;
        String shape = s.particleShape;
        hue = (hue + 17) % 360;
        double k = JBUIScale.scale(1f), x = px / k, y = py / k;
        Supplier<Color> colors = color != null ? () -> color : () -> hsl(hue + Math.random() * 360, 0.9, 0.62);
        Effects.Effect effect = Effects.ALL.get(shape);
        if (effect != null) {
            Effects.Origin from = new Effects.Origin(x, y, kind == Kind.BIG, s.particleSize / 4, text, colors.get());
            int count = kind == Kind.SUCK ? 6 : kind == Kind.BIG ? effect.bigCount() : effect.count();
            for (int i = 0; i < count; i++) {
                boolean ember = kind == Kind.SUCK && shape.equals("fireworks");   // 로켓은 빨려 들면 이상해서 불티로 바꾼다
                add(ember ? Effects.Spark.ember() : effect.maker().make(from, i), kind, x, y);
            }
            return;
        }
        boolean big = kind == Kind.BIG, image = shape.equals("image") && !pictures.isEmpty();   // 그림을 하나도 못 읽었으면 네모
        // 그림은 크고 눈에 띄어서 여러 장이면 어지럽다: 키 하나에 1장, Enter 폭죽만 3장
        int count = image ? big ? 3 : 1 : (int) Math.max(1, Math.round(s.particleCount * (big ? 3 : 1) * (0.5 + Math.random())));
        for (int i = 0; i < count; i++) {
            add(image ? new Particle.Picture(pictures.get((int) (Math.random() * pictures.size())), x, y, s.particleSize, s.gravity, big)
                    : new Particle.Solid(shape.equals("star") ? Particle.STAR : shape.equals("heart") ? Particle.HEART : null,
                    colors.get(), x, y, s.particleSize, s.gravity, big), kind, x, y);
        }
    }

    private void add(Particle p, Kind kind, double x, double y) {
        if (kind == Kind.SUCK) p.suckInto(x, y);
        if (particles.size() >= max) particles.remove(0);
        particles.add(p);
    }

    void show(Caption caption) { captions.add(caption); }

    /** 흐른 시간만큼 움직이고 다시 그릴 자리를 알린다. 남은 것이 없으면 false */
    boolean step(double now) {
        this.now = now;
        captions.removeIf(c -> c.isOver(now));
        if (particles.isEmpty() && captions.isEmpty() && painted == null) return false;
        double k = JBUIScale.scale(1f);
        for (int n = 0; clock + STEP_MS <= now; clock += STEP_MS) {
            if (++n > 6) {   // 화면이 잠깐 멈췄으면 밀린 만큼 다 따라잡지 않는다
                clock = now;
                break;
            }
            List<Particle> born = new ArrayList<>();   // 움직이는 도중에 생긴 입자(터진 불꽃 등)
            particles.removeIf(p -> !p.step(getHeight() / k, born::add));
            particles.addAll(born.subList(0, Math.max(0, Math.min(born.size(), max - particles.size()))));
        }
        Rectangle area = null;
        for (Particle p : particles) {
            int r = (int) Math.ceil(p.reach() * k) + 2;
            Rectangle one = new Rectangle((int) (p.x * k) - r, (int) (p.y * k) - r, 2 * r, 2 * r);
            if (area == null) area = one; else area.add(one);
        }
        for (Caption c : captions) {
            Rectangle a = c.area();
            Rectangle one = new Rectangle((int) (a.x * k), (int) (a.y * k), (int) (a.width * k) + 2, (int) (a.height * k) + 2);
            if (area == null) area = one; else area.add(one);
        }
        if (painted != null) repaint(painted);
        if (area != null) repaint(area);
        painted = area;
        return painted != null;
    }

    void clear() {
        particles.clear();
        captions.clear();
        painted = null;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        double k = JBUIScale.scale(1f);
        Graphics2D all = (Graphics2D) g0.create();
        all.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        all.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        all.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        all.scale(k, k);
        for (Particle p : particles) {
            Graphics2D g = (Graphics2D) all.create();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) p.alpha));
            g.translate(p.x, p.y);
            p.paint(g);
            g.dispose();
        }
        for (Caption c : captions) {
            Graphics2D g = (Graphics2D) all.create();
            c.paint(g, now);
            g.dispose();
        }
        all.dispose();
    }

    /** CSS 의 hsl() 과 같은 색. h 는 도(360 을 넘어도 됨), s·l 은 0~1 */
    static Color hsl(double h, double s, double l) {
        double v = l + s * Math.min(l, 1 - l);
        return Color.getHSBColor((float) (h % 360 / 360), (float) (v == 0 ? 0 : 2 * (1 - l / v)), (float) v);
    }
}
