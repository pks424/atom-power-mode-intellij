package com.pks424.powermode;

import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.Application;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ModalityState;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.editor.EditorKind;
import com.intellij.openapi.editor.colors.EditorFontType;
import com.intellij.openapi.editor.event.VisibleAreaListener;
import com.intellij.openapi.editor.ex.EditorEx;
import com.intellij.openapi.editor.highlighter.HighlighterIterator;
import com.intellij.openapi.util.Computable;
import com.intellij.openapi.util.Key;
import com.intellij.ui.scale.JBUIScale;

import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JRootPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.AWTEvent;
import java.awt.Color;
import java.awt.Container;
import java.awt.Font;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.HierarchyBoundsListener;
import java.awt.event.HierarchyEvent;
import java.awt.event.HierarchyListener;
import java.awt.event.InputMethodEvent;
import java.awt.image.BufferedImage;
import java.text.AttributedCharacterIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 입력을 받아 콤보를 세고, 지금 입력하는 편집기 위에 파티클 층과 콤보 표시를 겹쳐 놓는다.
 * 모든 메서드는 화면 스레드(EDT)에서만 부른다. 타이머는 움직이는 것이 있을 때만 돈다.
 */
@Service
public final class PowerModeService implements Disposable {
    private static final int FRAME_MS = 16, SHAKE_FULL = 100;   // 콤보 100 에서 가장 세게 흔들린다
    private static final String AIR_PROMPT = "com.intellij.air.frontend.prompt.AirPromptEditorTextField";   // JetBrains Air 입력칸. Air 가 없어도 돌도록 이름으로만 알아본다
    private static final String TAB_PANEL = "com.intellij.openapi.fileEditor.impl.EditorCompositePanel";   // 편집기 탭 하나의 화면 전체
    private static final int PROMPT_SPILL = 60;   // 파티클이 입력칸 밖으로 튈 여유
    /** 터미널 화면에만 붙는 표시이자 그 커서 자리(편집기 안 좌표). TerminalTyping 이 붙인다 */
    static final Key<Supplier<Point>> TERMINAL_CARET = Key.create("atom.power.mode.terminal.caret");

    private final ParticleLayer particles = new ParticleLayer();
    private ComboView comboView;               // 설정이 바뀌거나 화면에서 사라지면 버리고 다시 만든다
    private String lastCharacter;              // 랜덤일 때 같은 캐릭터가 잇달아 나오지 않게
    private List<BufferedImage> pictures;      // 「내 그림」 모양일 때 튈 그림들. null 이면 아직 안 읽었다
    private Editor editor;                     // 지금 층이 올라가 있는 편집기
    private final Timer frames = new Timer(FRAME_MS, e -> frame());
    private final Timer linger = new Timer(0, e -> frames.start());   // 졸던 캐릭터를 사라지게 할 때 깨운다

    // 흔들림: 편집기 컴포넌트를 shakeBase 에서 조금씩 옮긴다. shakePlaced 는 마지막으로 옮겨 놓은 자리
    private JComponent shaken;
    private Point shakeBase, shakePlaced;
    private double shakeUntil, shakeAmp;

    private final AWTEventListener ime = this::onIme;
    private final VisibleAreaListener onScroll = e -> repaintLayers();
    private final HierarchyListener onShowing = e -> {
        if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) place();   // 탭 전환
    };
    private final HierarchyBoundsListener onMoved = new HierarchyBoundsListener() {
        @Override public void ancestorMoved(HierarchyEvent e) { place(); }
        @Override public void ancestorResized(HierarchyEvent e) { place(); }
    };

    public PowerModeService() {
        linger.setRepeats(false);
        Toolkit.getDefaultToolkit().addAWTEventListener(ime, AWTEvent.INPUT_METHOD_EVENT_MASK);
    }

    static PowerModeService get() { return ApplicationManager.getApplication().getService(PowerModeService.class); }

    private static double now() { return System.nanoTime() / 1e6; }

    // ---------- 입력 ----------
    /** 편집기에 키 하나가 들어간 직후. key 는 Enter·Backspace 또는 그 밖의 아무 이름 */
    void typed(Editor target, String key) { typed(target, key, null); }

    /** text 는 방금 친 글자. 글자를 띄우는 효과에만 쓰고, 모르면 null */
    void typed(Editor target, String key, String text) {
        PowerModeSettings settings = PowerModeSettings.get();
        if (!settings.enabled || target == null || target.isDisposed()) return;
        Supplier<Point> terminal = target.getUserData(TERMINAL_CARET);
        if (terminal != null ? !settings.terminal
                : target.isViewer() || target.getEditorKind() != EditorKind.MAIN_EDITOR && !isPrompt(target)) return;
        double now = now();
        attach(target);
        int combo = comboView.combo() + 1;
        Font font = target.getColorsScheme().getFont(EditorFontType.BOLD);
        comboView.key(key, combo, font, target.getColorsScheme().getDefaultForeground(), now);
        Point caret = terminal != null ? terminal.get() : target.visualPositionToXY(target.getCaretModel().getVisualPosition());
        caret = SwingUtilities.convertPoint(target.getContentComponent(), caret, particles);
        boolean active = combo >= settings.activationThreshold;
        if (active && settings.particles && particles.getParent() != null) {
            Color color = settings.syntaxColor && terminal == null && !isPrompt(target) ? syntaxColor(target) : null;
            particles.burst(caret.x, caret.y + target.getLineHeight() * 0.7, settings, ParticleLayer.Kind.of(key, settings.keyEffects),
                    text, color, pictures, now);
        }
        if (comboView.getParent() != null) showCaptions(settings, combo, caret, now);
        if (active) startShake(settings, target.getComponent(), combo, now);
        linger.stop();
        frames.start();
    }

    /** 콤보 고비면 고비 연출, 아니면 10단위마다 감탄사 */
    private void showCaptions(PowerModeSettings s, int combo, Point caret, double now) {
        double k = JBUIScale.scale(1f);
        int width = (int) (particles.getWidth() / k), height = (int) (particles.getHeight() / k);
        Color color = ComboView.color(combo);
        String word = s.exclamations ? Caption.word(s.exclamationStyle, s.exclamationLanguage) : "";
        if (ComboView.isMilestone(combo) && s.milestoneEffect.equals("full")) {
            particles.show(Caption.flash(color, width, height, now));
            particles.show(Caption.big(combo, word, color, width, height, now));
        } else if (ComboView.isMilestone(combo) && s.milestoneEffect.equals("subtle")) {
            Rectangle r = SwingUtilities.convertRectangle(comboView.getParent(), comboView.getBounds(), particles);
            boolean below = r.y + r.height + 60 * k < particles.getHeight();   // 터미널처럼 낮은 화면이면 콤보 왼쪽에 띄운다
            particles.show(Caption.subtle(combo, word, color, (below ? r.x + r.width : r.x) / k,
                    below ? (r.y + r.height) / k + 8 : height / 2.0 - 20, now));
        } else if (!word.isEmpty() && combo % 10 == 0) {
            particles.show(Caption.exclaim(word, color, caret.x / k, caret.y / k, width, now));
        }
    }

    /** 저장한 직후: 코드 편집기 가운데에 도장을 찍는다. 콤보는 세지 않는다 */
    void saved(Editor target) {
        PowerModeSettings settings = PowerModeSettings.get();
        if (!settings.enabled || !settings.keyEffects || target == null || target.isDisposed()
                || target.isViewer() || target.getEditorKind() != EditorKind.MAIN_EDITOR) return;
        double now = now(), k = JBUIScale.scale(1f);
        attach(target);
        particles.show(Caption.stamp(particles.getWidth() / k / 2, particles.getHeight() / k / 2, now));
        startShake(settings, target.getComponent(), comboView.combo(), now);
        frames.start();
    }

    /** 커서 바로 앞 글자의 문법 색 */
    private static Color syntaxColor(Editor e) {
        return ApplicationManager.getApplication().runReadAction((Computable<Color>) () -> {
            HighlighterIterator at = ((EditorEx) e).getHighlighter().createIterator(Math.max(0, e.getCaretModel().getOffset() - 1));
            Color color = at.atEnd() ? null : at.getTextAttributes().getForegroundColor();
            return color != null ? color : e.getColorsScheme().getDefaultForeground();
        });
    }

    /** 한글처럼 조합해서 넣는 글자. 조합 중인 글자가 바뀔 때마다 키 하나로 센다(확정만 하는 이벤트는 세지 않는다) */
    private void onIme(AWTEvent e) {
        if (!(e instanceof InputMethodEvent ie) || e.getID() != InputMethodEvent.INPUT_METHOD_TEXT_CHANGED) return;
        AttributedCharacterIterator text = ie.getText();
        if (text == null || text.getEndIndex() - text.getBeginIndex() <= ie.getCommittedCharacterCount()) return;
        for (Editor ed : EditorFactory.getInstance().getAllEditors()) {
            if (ed.getContentComponent() == e.getSource()) {
                char last = text.setIndex(text.getEndIndex() - 1);
                SwingUtilities.invokeLater(() -> typed(ed, "ime", String.valueOf(last)));   // 편집기가 글자를 넣은 뒤에 커서 자리를 잡는다
                return;
            }
        }
    }

    // ---------- 층 붙이기 ----------
    private static JViewport viewport(Editor e) { return ((EditorEx) e).getScrollPane().getViewport(); }

    private static boolean isPrompt(Editor e) {
        Container parent = e.getComponent().getParent();
        return parent != null && parent.getClass().getName().equals(AIR_PROMPT);
    }

    private void attach(Editor target) {
        PowerModeSettings s = PowerModeSettings.get();
        if (comboView == null) {
            boolean random = s.character.equals("random");
            lastCharacter = random ? randomCharacter() : s.character;
            comboView = new ComboView(s.showCombo && s.showCharacter ? lastCharacter : null, s.comboTimeout * 1000.0,
                    random ? ComboView.RANDOM_LINGER_MS : ComboView.PET_LINGER_MS);
        }
        if (pictures == null) {
            pictures = List.of();
            if (s.particleShape.equals("image")) loadPictures(s.particleImage);
        }
        if (editor != target) {
            detach();
            editor = target;
            editor.getScrollingModel().addVisibleAreaListener(onScroll);
            editor.getContentComponent().addHierarchyListener(onShowing);
            editor.getComponent().addHierarchyBoundsListener(onMoved);
        }
        place();
    }

    /** 직전 캐릭터를 뺀 나머지에서 하나 */
    private String randomCharacter() {
        List<String> ids = new ArrayList<>(Pet.ALL.keySet());
        ids.remove(lastCharacter);
        return ids.get((int) (Math.random() * ids.size()));
    }

    private void loadPictures(String path) {
        Application app = ApplicationManager.getApplication();
        app.executeOnPooledThread(() -> {
            List<BufferedImage> images = Pictures.load(path).images();
            app.invokeLater(() -> pictures = images, ModalityState.any());
        });
    }

    /** 편집기에서 층을 떼고 흔들던 것도 제자리에 돌려놓는다 */
    private void detach() {
        stopShake();
        particles.clear();
        remove(particles);
        if (comboView != null) remove(comboView);
        if (editor == null) return;
        editor.getScrollingModel().removeVisibleAreaListener(onScroll);
        editor.getContentComponent().removeHierarchyListener(onShowing);
        editor.getComponent().removeHierarchyBoundsListener(onMoved);
        editor = null;
    }

    /** 창의 층 묶음(JLayeredPane)에서 편집기가 보이는 자리에 맞춘다. 편집기가 가려졌으면 뗀다 */
    private void place() {
        if (editor == null || comboView == null) return;
        JViewport view = viewport(editor);
        JRootPane root = SwingUtilities.getRootPane(view);
        if (root == null || !editor.getContentComponent().isShowing()) {   // 떼어 내는 중에는 바깥쪽(view)이 아직 보인다고 나온다
            remove(particles);
            remove(comboView);
            return;
        }
        JLayeredPane panes = root.getLayeredPane();
        if (particles.getParent() != panes) {   // 편집기 바로 위, 팝업보다는 아래
            panes.add(particles, Integer.valueOf(JLayeredPane.DEFAULT_LAYER + 1));
        }
        Rectangle r = SwingUtilities.convertRectangle(view, new Rectangle(view.getSize()), panes);
        if (shaken != null) {   // 흔들린 만큼은 뺀다
            followLayout();
            r.translate(shakeBase.x - shakePlaced.x, shakeBase.y - shakePlaced.y);
        }
        Rectangle screen = r;   // 캐릭터는 이 자리의 오른쪽 위에 앉는다
        if (isPrompt(editor)) {   // Air 입력칸은 낮아서 탭 화면 전체를 쓴다. 탭이 없는 팝업이면 파티클만 입력칸 둘레까지 튀게 한다
            Container tab = view;
            while (tab != null && !tab.getClass().getName().equals(TAB_PANEL)) tab = tab.getParent();
            screen = tab == null ? null : SwingUtilities.convertRectangle(tab, new Rectangle(tab.getSize()), panes);
            int spill = JBUIScale.scale(PROMPT_SPILL);
            r = screen != null ? screen : new Rectangle(r.x - spill, r.y - spill, r.width + 2 * spill, r.height + 2 * spill).intersection(new Rectangle(panes.getSize()));
        }
        particles.setBounds(r);
        if (screen == null || !PowerModeSettings.get().showCombo) {   // 탭이 아닌 작은 팝업 입력창에는 앉힐 자리가 없다
            remove(comboView);
            return;
        }
        if (comboView.getParent() != panes) panes.add(comboView, Integer.valueOf(JLayeredPane.DEFAULT_LAYER + 2));
        int right = JBUIScale.scale(10), top = JBUIScale.scale(comboView.topGap());
        comboView.setLocation(screen.x + screen.width - comboView.getWidth() - right, screen.y + top);
    }

    private static void remove(JComponent c) {
        if (c.getParent() instanceof JComponent parent) {
            parent.remove(c);
            parent.repaint(c.getBounds());
        }
    }

    private void repaintLayers() {
        particles.repaint();
        if (comboView != null) comboView.repaint();
    }

    // ---------- 프레임 ----------
    private void frame() {
        double now = now();
        boolean busy = particles.step(now) | stepShake(now);
        if (comboView != null) {
            busy |= comboView.step(now);
            if (!busy && comboView.isLingering()) {
                linger.setInitialDelay((int) Math.max(1, comboView.lingerLeft(now)));
                linger.restart();
            }
            if (!comboView.isVisible()) {   // 사라졌으면 버린다. 랜덤이면 다음에는 다른 캐릭터가 나온다
                remove(comboView);
                comboView = null;
            }
        }
        if (!busy) frames.stop();
    }

    // ---------- 흔들림 ----------
    /** 시작 콤보에서 0.3배로 흔들리기 시작해 콤보 100(시작 콤보가 더 크면 그 콤보)에서 설정한 세기가 된다 */
    private void startShake(PowerModeSettings s, JComponent c, int combo, double now) {
        if (!s.shake || combo < s.shakeFrom) return;
        if (shaken != c) stopShake();
        if (shaken == null) {
            shaken = c;
            shakeBase = shakePlaced = c.getLocation();
        }
        boolean full = s.shakeFrom == 0 || combo >= Math.max(SHAKE_FULL, s.shakeFrom);
        shakeAmp = s.shakeIntensity * (full ? 1 : 0.3 + 0.7 * (combo - s.shakeFrom) / (SHAKE_FULL - s.shakeFrom));
        shakeUntil = now + s.shakeDuration;
    }

    private boolean stepShake(double now) {
        if (shaken == null) return false;
        if (now >= shakeUntil) {
            stopShake();
            return false;
        }
        followLayout();
        shakePlaced = new Point(shakeBase.x + offset(), shakeBase.y + offset());
        shaken.setLocation(shakePlaced);
        return true;
    }

    /** 그 사이 IDE 가 화면을 다시 배치해 편집기를 옮겼으면 그 자리를 새 기준으로 삼는다 */
    private void followLayout() {
        if (!shaken.getLocation().equals(shakePlaced)) shakeBase = shakePlaced = shaken.getLocation();
    }

    private int offset() { return (int) Math.round((Math.random() - 0.5) * 2 * JBUIScale.scale((float) shakeAmp)); }

    private void stopShake() {
        if (shaken == null) return;
        JComponent c = shaken;
        shaken = null;
        if (c.getLocation().equals(shakePlaced)) c.setLocation(shakeBase);
    }

    // ---------- 정리 ----------
    /** 설정이 바뀌었을 때: 모두 걷어 내고 다음 입력에서 새 설정으로 다시 만든다 */
    void reset() {
        frames.stop();
        linger.stop();
        detach();
        comboView = null;
        pictures = null;
    }

    void editorClosed(Editor closed) {
        if (closed == editor) detach();
    }

    @Override
    public void dispose() {
        Toolkit.getDefaultToolkit().removeAWTEventListener(ime);
        reset();
    }
}
