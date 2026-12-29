package com.pks424.powermode;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.font.TextLayout;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 그림 효과 9종. VS Code판 core/powermode-core.js 의 EFFECTS 를 옮긴 것이라 숫자도 그쪽과 같다.
 * 캔버스의 빛 더하기(lighter)와 그림자 번짐은 자바 화면에 없어서 옅은 겹침으로 흉내 낸다.
 */
final class Effects {
    /** 어디서 무엇이 튀는가. scale 은 크기 배율(파티클 크기 4 가 1배), text 는 방금 친 글자(없으면 null), color 는 글자 효과만 쓴다 */
    record Origin(double x, double y, boolean big, double scale, String text, Color color) {}

    /** 효과 하나. count 는 키 하나에, bigCount 는 Enter 폭죽에 나오는 개수 */
    record Effect(int count, int bigCount, Maker maker) {}

    interface Maker { Particle make(Origin from, int index); }

    static final Map<String, Effect> ALL = Map.of(
            "sakura", new Effect(2, 16, Petal::new),
            "daisy", new Effect(1, 8, Daisy::new),
            "snow", new Effect(2, 12, Snowflake::new),
            "dandelion", new Effect(2, 22, Dandelion::new),
            "firefly", new Effect(2, 12, Firefly::new),
            "meteor", new Effect(1, 3, Meteor::new),
            "fireworks", new Effect(1, 3, Rocket::new),
            "bubble", new Effect(1, 6, Bubble::new),
            "floatchar", new Effect(1, 1, FloatingText::new));

    private static <T> T pick(List<T> list) { return list.get((int) (Math.random() * list.size())); }

    static Color alpha(Color c, double a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) Math.round(255 * Math.max(0, Math.min(1, a))));
    }

    private static Shape circle(double r) { return new Ellipse2D.Double(-r, -r, 2 * r, 2 * r); }

    static BasicStroke round(double width) {
        return new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    /** 지나온 자리를 잇는 꼬리. 머리에 가까울수록 굵고 진하다 */
    private static void paintTail(Graphics2D g, ArrayDeque<Point2D> trail, double x, double y, Color color, double strength, double width) {
        Point2D before = null;
        int i = 0;
        for (Point2D p : trail) {
            double near = (double) i++ / trail.size();
            if (before != null) {
                g.setColor(alpha(color, strength * near));
                g.setStroke(round(width * near));
                g.draw(new Line2D.Double(before.getX() - x, before.getY() - y, p.getX() - x, p.getY() - y));
            }
            before = p;
        }
    }

    // ---------- 벚꽃잎: 끝이 갈라진 꽃잎이 뒤집히며 흩날린다 ----------
    private static final class Petal extends Particle {
        private static final Shape SHAPE = shape();
        private static final Paint PINK = new GradientPaint(0, -0.1f, new Color(0xffe9f0), 0, -1, new Color(0xff9fc0));
        private final double size, spin = random(-0.08, 0.08);
        private double angle = random(0, 6), phase = random(0, 6);

        Petal(Origin from, int index) {
            x = from.x;
            y = from.y;
            vx = random(-1.6, 1.6);
            vy = random(-2.6, -1);
            gravity = 0.045;
            decay = 0.98;
            size = random(6, 9) * from.scale;
        }

        private static Shape shape() {
            Path2D p = new Path2D.Double();
            p.moveTo(0, 0);
            p.curveTo(-0.7, -0.3, -0.55, -1, -0.18, -1);
            p.lineTo(0, -0.8);
            p.lineTo(0.18, -1);
            p.curveTo(0.55, -1, 0.7, -0.3, 0, 0);
            return p;
        }

        @Override
        double reach() { return size * 1.2; }

        @Override
        boolean move(Consumer<Particle> born) {
            phase += 0.1;
            x += Math.sin(phase) * 0.9;
            angle += spin;
            vy = Math.min(vy, 1.1);
            return true;
        }

        @Override
        void paint(Graphics2D g) {
            g.rotate(angle);
            g.scale(size * (0.35 + 0.65 * Math.abs(Math.sin(phase * 0.7))), size);   // 뒤집히는 느낌
            g.setPaint(PINK);
            g.fill(SHAPE);
        }
    }

    // ---------- 데이지: 톡 튀어 나와 빙글 돌며 피어난다 ----------
    private static final class Daisy extends Particle {
        private static final Color OUTLINE = new Color(170, 180, 200, 180);
        private static final Paint CENTER = new RadialGradientPaint(0, 0, 0.3f, new float[]{0, 0.75f, 1},
                new Color[]{new Color(0xffc21a), new Color(0xf5a300), new Color(0xd98400)});
        private static final Shape PETAL = new Ellipse2D.Double(-0.14, -1.04, 0.28, 0.84);
        private final double fullSize, spin = random(-0.06, 0.06);
        private final int petals = (int) random(16, 21);
        private double size, angle = random(0, 6);

        Daisy(Origin from, int index) {
            x = from.x;
            y = from.y;
            vx = random(-1.6, 1.6);
            vy = random(-3.2, -1.5);
            gravity = 0.08;
            decay = 0.972;
            size = from.scale;
            fullSize = random(9, 14) * from.scale;
        }

        @Override
        double reach() { return fullSize * 1.1; }

        @Override
        boolean move(Consumer<Particle> born) {
            size += (fullSize - size) * 0.25;
            angle += spin;
            return true;
        }

        @Override
        void paint(Graphics2D g) {
            g.rotate(angle);
            g.scale(size, size);
            g.setStroke(new BasicStroke((float) (0.6 / size)));
            for (int i = 0; i < petals; i++) {
                g.rotate(Math.PI * 2 / petals);
                g.setColor(Color.WHITE);
                g.fill(PETAL);
                g.setColor(OUTLINE);
                g.draw(PETAL);
            }
            g.setPaint(CENTER);
            g.fill(circle(0.3));
        }
    }

    // ---------- 눈송이: 육각 결정이 살랑살랑 내려온다 ----------
    private static final class Snowflake extends Particle {
        private static final Shape SHAPE = shape();
        private static final Color ICE = new Color(0xe8f4ff), GLOW = new Color(150, 205, 255, 90);
        private final double size, spin = random(-0.03, 0.03);
        private double angle = random(0, 1), phase = random(0, 6);

        Snowflake(Origin from, int index) {
            x = from.x + random(-8, 8);
            y = from.y - 4;
            vx = random(-0.6, 0.6);
            vy = random(-1.8, -0.6);
            gravity = 0.04;
            decay = 0.982;
            size = random(4, 8) * from.scale;
        }

        /** 가지 6개, 가지마다 잔가지 둘 */
        private static Shape shape() {
            Path2D p = new Path2D.Double();
            for (int i = 0; i < 6; i++) {
                double a = i * Math.PI / 3, c = Math.cos(a), s = Math.sin(a);
                double[][] lines = {{0, 0, 0, -1}, {0, -0.55, 0.25, -0.8}, {0, -0.55, -0.25, -0.8}};
                for (double[] l : lines) {
                    p.moveTo(l[0] * c - l[1] * s, l[0] * s + l[1] * c);
                    p.lineTo(l[2] * c - l[3] * s, l[2] * s + l[3] * c);
                }
            }
            return p;
        }

        @Override
        double reach() { return size + 3; }

        @Override
        boolean move(Consumer<Particle> born) {
            phase += 0.06;
            x += Math.sin(phase) * 0.6;
            angle += spin;
            vy = Math.min(vy, 0.9);
            return true;
        }

        @Override
        void paint(Graphics2D g) {
            g.rotate(angle);
            g.scale(size, size);
            g.setColor(GLOW);
            g.setStroke(round(3.4 / size));
            g.draw(SHAPE);
            g.setColor(ICE);
            g.setStroke(round(1.3 / size));
            g.draw(SHAPE);
        }
    }

    // ---------- 민들레 홀씨: 바람에 날려 오른쪽 위로 떠오른다 ----------
    private static final class Dandelion extends Particle {
        private static final Color STALK = new Color(235, 235, 240, 204), SEED = new Color(0x9c7a4e),
                FLUFF = new Color(255, 255, 255, 140), HAZE = new Color(255, 255, 255, 31);
        private static final Shape SEED_SHAPE = new Ellipse2D.Double(-1, -2.6, 2, 5.2);
        private final double size;
        private final Path2D fluff = new Path2D.Double();   // 줄기 쪽만 비우고 거의 한 바퀴
        private double phase = random(0, 6);

        Dandelion(Origin from, int index) {
            x = from.x + random(-4, 4);
            y = from.y - 4;
            vx = from.big ? random(0.8, 3) : random(-0.3, 1);
            vy = from.big ? random(-2.2, -0.6) : random(-1.2, -0.5);
            decay = 0.988;
            size = random(6, 10) * from.scale;
            int hairs = (int) random(20, 27);
            for (int i = 0; i < hairs; i++) {
                double a = Math.PI / 2 + 0.55 + i / (hairs - 1.0) * (Math.PI * 2 - 1.1), length = size * (0.85 + 0.15 * Math.sin(i * 2.3));
                fluff.moveTo(0, 0);
                fluff.lineTo(Math.cos(a) * length, Math.sin(a) * length);
            }
        }

        @Override
        double reach() { return size * 2.4 + 4; }

        @Override
        boolean move(Consumer<Particle> born) {
            phase += 0.05;
            vx = vx * 0.985 + 0.012;
            vy = Math.max(vy * 0.98 - 0.004, -1.3);
            x += Math.sin(phase) * 0.4;
            return true;
        }

        @Override
        void paint(Graphics2D g) {
            g.rotate(Math.sin(phase) * 0.35 + vx * 0.12);
            g.setColor(HAZE);
            g.fill(circle(size * 0.9));
            g.setColor(FLUFF);
            g.setStroke(new BasicStroke(0.5f));
            g.draw(fluff);
            g.setColor(STALK);
            g.setStroke(new BasicStroke(0.7f));
            g.draw(new Line2D.Double(0, size * 2.2, 0, 0));
            g.translate(0, size * 2.35);
            g.setColor(SEED);
            g.fill(SEED_SHAPE);
        }
    }

    // ---------- 반딧불이: 깜빡이며 이리저리 헤맨다 ----------
    private static final class Firefly extends Particle {
        private final double radius;
        private double phase = random(0, 6);

        Firefly(Origin from, int index) {
            x = from.x + random(-6, 6);
            y = from.y + random(-6, 6);
            vx = random(-0.6, 0.6);
            vy = random(-0.8, 0.2);
            decay = 0.99;
            radius = random(2, 3.2) * 4 * from.scale;
        }

        @Override
        double reach() { return radius; }

        @Override
        boolean move(Consumer<Particle> born) {
            phase += 0.15;
            vx = (vx + random(-0.08, 0.08)) * 0.97;
            vy = (vy + random(-0.08, 0.07)) * 0.97;
            return true;
        }

        @Override
        void paint(Graphics2D g) {
            double on = 0.35 + 0.65 * Math.abs(Math.sin(phase * 0.6));
            g.setPaint(new RadialGradientPaint(0, 0, (float) radius, new float[]{0, 0.3f, 1},
                    new Color[]{alpha(new Color(230, 255, 140), on), alpha(new Color(170, 240, 60), on * 0.5), new Color(120, 200, 0, 0)}));
            g.fill(circle(radius));
        }
    }

    // ---------- 별똥별: 살짝 위에서 사선으로 떨어진다. 머리 모양·색·꼬리 길이가 매번 다르다 ----------
    private static final class Meteor extends Particle {
        private static final List<Color> COLORS = List.of(new Color(0xffe9a8), new Color(0xffc8dd), new Color(0xbde0fe),
                new Color(0xcdb4db), new Color(0xcaffbf));
        private static final List<Shape> HEADS = List.of(STAR, STAR, TWINKLE, circle(0.6), HEART);
        private final double size, spin = random(-0.2, 0.2);
        private final int tailLength = (int) random(6, 14);
        private final boolean crumbs = Math.random() < 0.5;
        private final Color color = pick(COLORS);
        private final Shape head = pick(HEADS);
        private final ArrayDeque<Point2D> trail = new ArrayDeque<>();
        private double angle;

        Meteor(Origin from, int index) {
            double direction = random(2.25, 2.45), speed = random(3, 4.2);
            x = from.x + random(18, from.big ? 70 : 40);
            y = from.y - random(25, from.big ? 70 : 45);
            vx = Math.cos(direction) * speed;
            vy = Math.sin(direction) * speed;
            decay = random(0.94, 0.96);
            size = random(5.5, 9) * from.scale;
        }

        @Override
        double reach() { return size + tailLength * 4.3; }

        @Override
        boolean move(Consumer<Particle> born) {
            trail.add(new Point2D.Double(x, y));
            if (trail.size() > tailLength) trail.remove();
            angle += spin;
            if (crumbs && Math.random() < 0.25) born.accept(new Glitter(x, y, random(0, 0.3), 0.8, 0.93));
            return true;
        }

        @Override
        void paint(Graphics2D g) {
            paintTail(g, trail, x, y, color, 0.6, size * 0.5);
            g.rotate(angle);
            g.scale(size, size);
            g.setColor(color);
            g.fill(head);
        }
    }

    // ---------- 글자 떠오르기: 방금 친 글자가 커지며 떠오른다 ----------
    private static final class FloatingText extends Particle {
        private final String text;
        private final Color color;
        private final double grow;
        private double size;

        FloatingText(Origin from, int index) {
            text = from.text != null && !from.text.isBlank() ? from.text : from.big ? "↵" : "·";
            color = from.color;
            x = from.x;
            y = from.y - 6;
            vx = random(-0.4, 0.4);
            vy = -1.6;
            decay = 0.95;
            size = 18 * from.scale;
            grow = 0.9 * from.scale;
        }

        @Override
        double reach() { return size + 8; }

        @Override
        boolean move(Consumer<Particle> born) {
            size += grow;
            return true;
        }

        @Override
        void paint(Graphics2D g) { paintGlowing(g, text, font(Font.BOLD, size), color, 6); }
    }

    /** Dialog 는 한글·일본어·중국어를 모두 그린다 */
    static Font font(int style, double size) { return new Font(Font.DIALOG, style, 1).deriveFont((float) size); }

    /** 원점을 가운데로 하는 빛나는 글씨. glow 는 번지는 폭 */
    static void paintGlowing(Graphics2D g, String text, Font font, Color color, double glow) {
        Shape outline = new TextLayout(text, font, g.getFontRenderContext()).getOutline(null);
        Rectangle2D box = outline.getBounds2D();
        g.translate(-box.getCenterX(), -box.getCenterY());
        g.setColor(alpha(color, 0.05));
        for (int i = 8; i > 0; i--) {
            g.setStroke(round(glow * i / 4));
            g.draw(outline);
        }
        g.setColor(color);
        g.fill(outline);
    }

    // ---------- 비눗방울: 떠올라 흔들리다가 톡 터진다 ----------
    private static final class Bubble extends Particle {
        private double size, phase = random(0, 6), life = random(40, 70);

        Bubble(Origin from, int index) {
            x = from.x + random(-6, 6);
            y = from.y;
            vx = random(-0.4, 0.4);
            vy = random(-1.4, -0.7);
            decay = 0.995;
            size = random(5, from.big ? 14 : 10) * from.scale;
        }

        @Override
        double reach() { return size * 1.1; }

        @Override
        boolean move(Consumer<Particle> born) {
            phase += 0.08;
            x += Math.sin(phase) * 0.5;
            if (--life < 0) {
                alpha *= 0.6;
                size *= 1.08;
            }
            return true;
        }

        @Override
        void paint(Graphics2D g) {
            double hue = phase * 40;
            Point2D center = new Point2D.Double(), shine = new Point2D.Double(-size * 0.3, -size * 0.3);
            g.setPaint(new RadialGradientPaint(center, (float) size, shine, new float[]{0.1f, 0.7f, 1}, new Color[]{new Color(255, 255, 255, 128),
                    alpha(ParticleLayer.hsl(hue, 0.9, 0.75), 0.12), alpha(ParticleLayer.hsl(hue + 120, 0.9, 0.75), 0.6)},
                    java.awt.MultipleGradientPaint.CycleMethod.NO_CYCLE));
            g.fill(circle(size));
        }
    }

    // ---------- 불꽃놀이: 위로 올라가 국화·버드나무·하트 중 하나로 터진다 ----------
    private static final class Rocket extends Particle {
        private static final Color TAIL = new Color(255, 200, 120), HEAD = new Color(0xfff3d0);
        private final boolean big;
        private final double scale;
        private final ArrayDeque<Point2D> trail = new ArrayDeque<>();

        Rocket(Origin from, int index) {
            big = from.big;
            scale = from.scale;
            x = from.x + (big ? (index - 1) * 12 : 0);   // Enter 는 부채꼴로 세 발
            y = from.y;
            vx = big ? (index - 1) * 0.9 + random(-0.3, 0.3) : random(-0.9, 0.9);
            vy = big ? random(-7.5, -6) : random(-5.4, -4.6);
            gravity = 0.12;
            decay = 1;
        }

        @Override
        double reach() { return 64; }

        @Override
        boolean move(Consumer<Particle> born) {
            trail.add(new Point2D.Double(x, y));
            if (trail.size() > 8) trail.remove();
            if (vy <= -0.6 && y >= 12) return true;
            burst(born);   // 꼭대기나 화면 위 끝에서 터진다
            return false;
        }

        @Override
        void paint(Graphics2D g) {
            paintTail(g, trail, x, y, TAIL, 1, 2);
            g.setColor(HEAD);
            g.fill(circle(1.8));
        }

        private void burst(Consumer<Particle> born) {
            double speed = (big ? 4.6 : 3.2) * scale;
            switch ((int) random(0, 3)) {
                case 0 -> {   // 하트
                    int n = big ? 36 : 26;
                    double hue = random(325, 355), v = speed / 16 * 1.05;
                    for (int i = 0; i < n; i++) {
                        double t = i * Math.PI * 2 / n;
                        double up = 13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t);
                        born.accept(new Spark(x, y, 16 * Math.pow(Math.sin(t), 3) * v, -up * v,
                                ParticleLayer.hsl(hue + random(-8, 8), 1, 0.72), 0.02, 0.92, 0.945, 3, false));
                    }
                }
                case 1 -> {   // 버드나무: 금빛 가지가 길게 늘어진다
                    int n = big ? 36 : 22;
                    for (int i = 0; i < n; i++) {
                        double a = i * Math.PI * 2 / n, v = speed * random(0.7, 1);
                        born.accept(new Spark(x, y, Math.cos(a) * v, Math.sin(a) * v,
                                ParticleLayer.hsl(random(38, 48), 1, random(0.60, 0.72)), 0.06, 0.95, 0.968, 6, Math.random() < 0.4));
                    }
                }
                default -> {  // 국화: 동그랗게 퍼진다
                    int n = big ? 40 : 24;
                    double hue = random(20, 380);
                    for (int i = 0; i < n; i++) {
                        double a = i * Math.PI * 2 / n, v = speed * random(0.85, 1.05);
                        born.accept(new Spark(x, y, Math.cos(a) * v, Math.sin(a) * v,
                                ParticleLayer.hsl(hue + random(-20, 20), 1, 0.65), 0.05, 0.93, 0.94, 3, Math.random() < 0.7));
                    }
                }
            }
            born.accept(new Flash(x, y, (big ? 16 : 10) * scale));
        }
    }

    // ---------- 다른 효과가 만드는 입자 ----------
    /** 불꽃 한 가닥: 짧은 꼬리를 달고 퍼지다가 느려진다 */
    static final class Spark extends Particle {
        private final Color color;
        private final double drag, tail;
        private boolean glitters;

        Spark(double x, double y, double vx, double vy, Color color, double gravity, double drag, double decay, double tail, boolean glitters) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.color = color;
            this.gravity = gravity;
            this.drag = drag;
            this.decay = decay;
            this.tail = tail;
            this.glitters = glitters;
        }

        /** Backspace 때 로켓 대신 빨려 드는 불티 */
        static Spark ember() { return new Spark(0, 0, 0, 0, ParticleLayer.hsl(random(30, 50), 1, 0.7), 0, 1, 0.96, 3, false); }

        @Override
        double reach() { return 3 + tail * Math.hypot(vx, vy) * 1.1; }

        @Override
        boolean move(Consumer<Particle> born) {
            vx *= drag;
            vy *= drag;
            if (glitters && alpha < 0.35) {   // 사라질 즈음 반짝이 가루를 남긴다
                glitters = false;
                for (int i = 0; i < 3; i++) born.accept(new Glitter(x + random(-2, 2), y, random(0, 0.4), 1, 0.965));
            }
            return true;
        }

        @Override
        void paint(Graphics2D g) {
            g.setColor(color);
            g.setStroke(round(2));
            g.draw(new Line2D.Double(-vx * tail, -vy * tail, 0, 0));
            g.fill(circle(1.6));
        }
    }

    /** 반짝이 가루 */
    private static final class Glitter extends Particle {
        private static final Color GOLD = new Color(0xffe08a);
        private double phase = random(0, 6);

        Glitter(double x, double y, double fall, double alpha, double decay) {
            this.x = x;
            this.y = y;
            this.alpha = alpha;
            this.decay = decay;
            vx = random(-0.2, 0.2);
            vy = fall;
            gravity = 0.02;
        }

        @Override
        double reach() { return 2; }

        @Override
        boolean move(Consumer<Particle> born) {
            phase += 0.5;
            return true;
        }

        @Override
        void paint(Graphics2D g) {
            g.setColor(alpha(GOLD, 0.3 + 0.7 * Math.abs(Math.sin(phase))));
            g.fill(new Rectangle2D.Double(-1.1, -1.1, 2.2, 2.2));
        }
    }

    /** 터지는 순간의 번쩍임 */
    private static final class Flash extends Particle {
        private final double radius;

        Flash(double x, double y, double radius) {
            this.x = x;
            this.y = y;
            this.radius = radius;
            decay = 0.7;
        }

        @Override
        double reach() { return radius; }

        @Override
        void paint(Graphics2D g) {
            g.setPaint(new RadialGradientPaint(0, 0, (float) radius, new float[]{0, 1},
                    new Color[]{new Color(255, 255, 240, 230), new Color(255, 220, 150, 0)}));
            g.fill(circle(radius));
        }
    }

    private Effects() {}
}
