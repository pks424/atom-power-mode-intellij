package com.pks424.powermode;

import com.intellij.openapi.application.Application;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ModalityState;
import com.intellij.openapi.editor.colors.EditorColorsManager;
import com.intellij.openapi.editor.colors.EditorColorsScheme;
import com.intellij.openapi.editor.colors.EditorFontType;
import com.intellij.ui.JBColor;
import com.intellij.util.ui.JBUI;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Supplier;

/** 설정 화면의 미리보기. 저절로 글을 치며 지금 고른(아직 적용하지 않은) 파티클을 보여 준다. 화면에 보이는 동안만 돈다 */
final class Preview extends JPanel {
    private static final String KEYS = "power mode!!\b\b\n";   // 되풀이해서 치는 키. \b 는 Backspace, \n 은 Enter
    private static final double KEY_MS = 160;
    private static final Color KEYWORD = new Color(0xcf8e6d);   // 「문법 색」을 고르면 보여 줄 색

    private final Supplier<PowerModeSettings> draft;
    private final JLabel pictureNote;   // 그림을 몇 장 읽었는지 알려 주는 자리
    private final ParticleLayer particles = new ParticleLayer();
    private final Timer frames = new Timer(16, e -> frame());
    private String line = "", loadedFrom = "";
    private int next;
    private double nextAt;
    private List<BufferedImage> pictures = List.of();

    Preview(Supplier<PowerModeSettings> draft, JLabel pictureNote) {
        super(new BorderLayout());
        this.draft = draft;
        this.pictureNote = pictureNote;
        add(particles);
        setPreferredSize(new Dimension(JBUI.scale(420), JBUI.scale(130)));
        setMinimumSize(getPreferredSize());   // 설정 창이 좁아도 눌리지 않게
        setBorder(JBUI.Borders.customLine(JBColor.border()));
    }

    @Override
    public void addNotify() {
        super.addNotify();
        frames.start();
    }

    @Override
    public void removeNotify() {
        frames.stop();
        super.removeNotify();
    }

    private void frame() {
        double now = System.nanoTime() / 1e6;
        if (now >= nextAt) {
            nextAt = now + KEY_MS;
            press(KEYS.charAt(next++ % KEYS.length()), draft.get(), now);
        }
        particles.step(now);
    }

    private void press(char c, PowerModeSettings s, double now) {
        loadPictures(s.particleShape.equals("image") ? s.particleImage : "");
        String key = c == '\n' ? "Enter" : c == '\b' ? "Backspace" : "char";
        if (s.particles) {
            particles.burst(caretX(), getHeight() * 0.6, s, ParticleLayer.Kind.of(key, s.keyEffects), key.equals("char") ? String.valueOf(c) : null,
                    s.syntaxColor ? KEYWORD : null, pictures, now);
        }
        line = c == '\n' ? "" : c == '\b' ? line.substring(0, line.length() - 1) : line + c;
        repaint();
    }

    private void loadPictures(String path) {
        if (path.equals(loadedFrom)) return;
        loadedFrom = path;
        pictures = List.of();
        pictureNote.setText(" ");
        if (path.isBlank()) return;
        Application app = ApplicationManager.getApplication();
        app.executeOnPooledThread(() -> {
            Pictures.Loaded loaded = Pictures.load(path);
            app.invokeLater(() -> {
                if (!path.equals(loadedFrom)) return;   // 그 사이 경로가 바뀌었다
                pictures = loaded.images();
                pictureNote.setText(pictures.isEmpty() ? "읽을 수 있는 그림이 없어 네모가 튑니다"
                        : "그림 " + pictures.size() + "장" + (loaded.skipped() > 0 ? " (" + loaded.skipped() + "장은 크거나 읽을 수 없어 뺐습니다)" : ""));
            }, ModalityState.any());
        });
    }

    private static EditorColorsScheme scheme() { return EditorColorsManager.getInstance().getGlobalScheme(); }

    private int caretX() { return getWidth() / 3 + getFontMetrics(scheme().getFont(EditorFontType.PLAIN)).stringWidth(line); }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(scheme().getDefaultBackground());
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setColor(scheme().getDefaultForeground());
        g.setFont(scheme().getFont(EditorFontType.PLAIN));
        FontMetrics m = g.getFontMetrics();
        int base = (int) (getHeight() * 0.6);
        g.drawString(line, getWidth() / 3, base);
        g.fillRect(caretX(), base - m.getAscent(), JBUI.scale(2), m.getHeight());
        g.dispose();
    }
}
