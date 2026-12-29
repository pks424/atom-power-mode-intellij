package com.pks424.powermode;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

/**
 * 커서에서 튀어나온 입자 하나. 기본 모양(네모·별·하트·그림)은 여기에, 그림 효과는 Effects 에 있다.
 * 좌표와 크기는 모두 배율 100% 의 픽셀이다. 고해상도 확대는 ParticleLayer 가 그릴 때 한 번에 한다.
 */
abstract class Particle {
    double x, y, vx, vy, gravity, alpha = 1, decay = 0.94;
    private double targetX, targetY;
    private int framesLeft = -1;      // 빨려 드는 입자가 커서에 닿기까지 남은 프레임. -1 이면 보통 입자

    /** 원점(0,0)을 입자의 자리로 옮겨 놓고 부른다. 투명도 alpha 도 이미 걸려 있다 */
    abstract void paint(Graphics2D g);

    /** 그림이 자리에서 가장 멀리 닿는 거리. 다시 그릴 범위를 잡는 데 쓴다 */
    abstract double reach();

    /** 모양마다 다른 움직임. 새로 생기는 입자는 born 에 넣는다. false 면 바로 사라진다 */
    boolean move(Consumer<Particle> born) { return true; }

    /** 한 프레임(1/60초) 움직인다. 다 흐려졌거나 화면을 벗어나면 false */
    final boolean step(double height, Consumer<Particle> born) {
        if (framesLeft == 0) return false;
        if (framesLeft > 0) {   // 모양이 제멋대로 움직여도 제때 닿도록 프레임마다 다시 겨눈다
            vx = (targetX - x) / framesLeft;
            vy = (targetY - y) / framesLeft;
            framesLeft--;
        }
        vy += gravity;
        x += vx;
        y += vy;
        alpha *= decay;
        return alpha >= 0.03 && y <= height + 20 && y >= -60 && move(born);
    }

    /** 커서 둘레 원에서 출발해 18프레임 만에 커서로 빨려 들게 바꾼다 */
    void suckInto(double cx, double cy) {
        double angle = random(0, Math.PI * 2), radius = random(40, 80);
        x = cx + Math.cos(angle) * radius;
        y = cy + Math.sin(angle) * radius;
        targetX = cx;
        targetY = cy;
        framesLeft = 18;
        gravity = 0;
    }

    static double random(double from, double to) { return from + Math.random() * (to - from); }

    // ---------- 도형 (반지름 1) ----------
    static final Shape STAR = star(5, 0.45), TWINKLE = star(4, 0.3), HEART = heart();

    private static Shape star(int points, double inner) {
        Path2D path = new Path2D.Double();
        for (int i = 0; i < points * 2; i++) {
            double r = i % 2 == 0 ? 1 : inner, angle = i * Math.PI / points - Math.PI / 2;
            if (i == 0) path.moveTo(Math.cos(angle) * r, Math.sin(angle) * r);
            else path.lineTo(Math.cos(angle) * r, Math.sin(angle) * r);
        }
        path.closePath();
        return path;
    }

    private static Shape heart() {
        Path2D path = new Path2D.Double();
        path.moveTo(0, 0.7);
        path.curveTo(-1.2, -0.1, -0.5, -0.9, 0, -0.3);
        path.curveTo(0.5, -0.9, 1.2, -0.1, 0, 0.7);
        return path;
    }

    // ---------- 기본 모양 ----------
    /** 네모·별·하트·그림이 함께 쓰는 튀는 방식. big 이면 Enter 폭죽처럼 위로 크게 솟는다 */
    abstract static class Basic extends Particle {
        final double size;

        Basic(double x, double y, double size, double gravity, boolean big) {
            this.x = x;
            this.y = y;
            this.gravity = gravity;
            this.size = size * random(0.6, 1.4);
            vx = big ? random(-4, 4) : (Math.random() < 0.5 ? -1 : 1) * random(0.6, 2.8);
            vy = big ? -random(4, 9) : -random(1.2, 3.8);
        }
    }

    /** 색을 채운 도형. shape 가 null 이면 네모 */
    static final class Solid extends Basic {
        private final Shape shape;
        private final Color color;

        Solid(Shape shape, Color color, double x, double y, double size, double gravity, boolean big) {
            super(x, y, size, gravity, big);
            this.shape = shape;
            this.color = color;
        }

        @Override
        double reach() { return size * 2; }

        @Override
        void paint(Graphics2D g) {
            g.setColor(color);
            if (shape == null) {
                g.scale(size, size);
                g.translate(-0.5, -0.5);
                g.fillRect(0, 0, 1, 1);
            } else {
                g.scale(size * 1.9, size * 1.9);   // VS Code판의 글자(★·♥) 크기와 비슷하게
                g.fill(shape);
            }
        }
    }

    /** 사용자가 고른 그림. 알아볼 수 있게 옆으로 덜 튀고 거의 돌지 않는다 */
    static final class Picture extends Basic {
        private final BufferedImage image;
        private final double scale, spin = random(-0.015, 0.015);
        private double angle = random(-0.15, 0.15);

        Picture(BufferedImage image, double x, double y, double size, double gravity, boolean big) {
            super(x, y, size, gravity, big);
            this.image = image;
            vx *= 0.5;
            scale = this.size * 8 / Math.max(image.getWidth(), image.getHeight());   // 긴 변을 파티클 크기의 8배로
        }

        @Override
        double reach() { return size * 6; }

        @Override
        boolean move(Consumer<Particle> born) {
            angle += spin;
            return true;
        }

        @Override
        void paint(Graphics2D g) {
            g.rotate(angle);
            g.scale(scale, scale);
            g.translate(-image.getWidth() / 2.0, -image.getHeight() / 2.0);
            g.drawImage(image, 0, 0, null);
        }
    }
}
