package com.pks424.powermode;

import com.intellij.ui.scale.JBUIScale;

import javax.swing.JComponent;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/** 편집기 오른쪽 위의 콤보 표시. 캐릭터 모드면 캐릭터 아래에 작은 숫자, 숫자 모드면 큰 숫자를 그린다 */
final class ComboView extends JComponent {
    private static final double POP_MS = 110, FADE_MS = 1000;
    static final double PET_LINGER_MS = 5 * 60 * 1000, RANDOM_LINGER_MS = 60 * 1000;   // 콤보가 끝난 캐릭터는 이만큼 졸다가 사라진다. 랜덤이면 짧게 졸고 자리를 넘긴다

    private final double timeoutMs;   // 0 이면 콤보가 끝나지 않는다
    private final double lingerMs;
    private Pet pet;               // 숫자 모드면 null
    private int combo;
    private double lastKey, now;
    private Color textColor = Color.WHITE;

    /** character 가 null 이면 숫자 모드 */
    ComboView(String character, double timeoutMs, double lingerMs) {
        this.timeoutMs = timeoutMs;
        this.lingerMs = lingerMs;
        if (character != null) pet = new Pet(character, timeoutMs > 0 ? timeoutMs : 10_000);
        setSize(getPreferredSize());
        setVisible(false);   // 첫 키에 나타난다
    }

    @Override
    public boolean contains(int x, int y) { return false; }   // 마우스는 아래 편집기로 지나가게

    @Override
    public Dimension getPreferredSize() {
        return pet == null ? new Dimension(JBUIScale.scale(190), JBUIScale.scale(86))
                : new Dimension(pet.stageWidth() * JBUIScale.scale(3), Pet.stageHeight() * JBUIScale.scale(3) + JBUIScale.scale(24));
    }

    /** 화면 위 끝에서 띄울 거리. 캐릭터는 뛰어오를 자리가 그림 위쪽에 이미 비어 있다 */
    int topGap() { return pet == null ? 9 : 0; }

    void key(String key, int combo, Font font, Color textColor, double now) {
        this.combo = combo;
        this.textColor = textColor;
        this.lastKey = this.now = now;
        setFont(font);
        if (pet != null) pet.key(key, combo, isMilestone(combo), now);
        setVisible(true);
        repaint();
    }

    /** 다음에 할 일: 계속 그리기(true) / 그릴 것 없음(false). 다 졸고 나면 {@link #lingerLeft} 로 사라질 때를 잡는다 */
    boolean step(double now) {
        this.now = now;
        boolean moving = pet != null && pet.step(now);
        boolean comboOn = combo > 0;
        if (timeoutMs > 0 && now - lastKey >= timeoutMs) combo = 0;
        boolean fading = pet != null && lingerLeft(now) <= 0 && isVisible();
        if (fading && lingerLeft(now) <= -FADE_MS || pet == null && combo == 0) setVisible(false);
        if (moving || comboOn || fading) repaint();
        return moving || combo > 0 && now - lastKey < Math.max(timeoutMs, POP_MS) || fading && isVisible();
    }

    /** 졸던 캐릭터가 흐려지기 시작할 때까지 남은 시간(밀리초). 숫자 모드는 콤보와 함께 바로 사라진다 */
    double lingerLeft(double now) { return timeoutMs == 0 ? Double.MAX_VALUE : lastKey + timeoutMs + lingerMs - now; }

    /** 캐릭터가 화면에 남아 졸고 있는가 */
    boolean isLingering() { return pet != null && combo == 0 && isVisible(); }

    int combo() { return combo; }

    static boolean isMilestone(int n) {
        return n == 50 || n == 100 || n == 200 || n == 500 || n >= 1000 && n % 1000 == 0;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        double fade = pet == null ? 0 : Math.min(1, Math.max(0, -lingerLeft(now) / FADE_MS));
        if (fade < 1) {
            if (pet != null) {
                Graphics2D gp = (Graphics2D) g.create();
                if (fade > 0) paintFaded(gp, (float) (1 - fade)); else pet.paint(gp, JBUIScale.scale(3), now, getFont());
                gp.dispose();
            }
            if (combo > 0) paintNumber(g);
        }
        g.dispose();
    }

    private void paintFaded(Graphics2D g, float alpha) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(getWidth(), getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gi = img.createGraphics();
        pet.paint(gi, JBUIScale.scale(3), now, getFont());
        gi.dispose();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        g.drawImage(img, 0, 0, null);
    }

    /** 콤보가 쌓일수록 파랑 → 빨강으로 달아오르는 색 */
    static Color color(int combo) { return ParticleLayer.hsl(Math.max(0, 200 - combo * 2), 0.85, 0.60); }

    /** 숫자는 누를 때마다 살짝 튀고, 아래 막대는 콤보가 끊길 때까지 줄어든다 */
    private void paintNumber(Graphics2D g) {
        Color color = color(combo);
        double pop = 1 + 0.35 * Math.pow(1 - Math.min(1, (now - lastKey) / POP_MS), 2);
        double left = timeoutMs == 0 ? 1 : Math.max(0, 1 - (now - lastKey) / timeoutMs);
        Font number = getFont().deriveFont(Font.BOLD, JBUIScale.scale(pet == null ? 48f : 14f));
        Font label = getFont().deriveFont(Font.PLAIN, JBUIScale.scale(pet == null ? 11f : 9f));
        FontMetrics nm = g.getFontMetrics(number), lm = g.getFontMetrics(label);
        String n = String.valueOf(combo);
        int nw = nm.stringWidth(n), lw = lm.stringWidth("COMBO"), w = getWidth(), h = getHeight();
        int barW = JBUIScale.scale(pet == null ? 110 : 60), barH = JBUIScale.scale(pet == null ? 3 : 2);
        int gap = JBUIScale.scale(4), nx, lx, ly, base, barX;
        if (pet == null) {   // 오른쪽 정렬: COMBO / 숫자 / 막대
            nx = w - nw - gap * 2;
            lx = w - lw - gap * 2;
            ly = lm.getAscent();
            base = h - barH - gap * 2;
            barX = w - barW - gap * 2;
        } else {             // 가운데 정렬: 숫자 COMBO / 막대
            nx = (w - nw - gap - lw) / 2;
            lx = nx + nw + gap;
            ly = base = h - barH - gap * 2;
            barX = (w - barW) / 2;
        }
        g.setFont(label);
        g.setColor(new Color(textColor.getRed(), textColor.getGreen(), textColor.getBlue(), 160));
        g.drawString("COMBO", lx, ly);
        g.setColor(new Color(textColor.getRed(), textColor.getGreen(), textColor.getBlue(), 38));
        g.fillRect(barX, h - barH - gap / 2, barW, barH);
        g.setColor(color);
        g.fillRect(barX, h - barH - gap / 2, (int) Math.round(barW * left), barH);
        g.setFont(number);
        double cx = nx + nw / 2.0, cy = base - nm.getAscent() / 3.0;
        g.translate(cx, cy);
        g.scale(pop, pop);
        g.drawString(n, (float) (nx - cx), (float) (base - cy));
    }
}
