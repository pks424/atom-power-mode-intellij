package com.pks424.powermode;

import com.intellij.openapi.Disposable;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.event.EditorFactoryEvent;
import com.intellij.openapi.editor.event.EditorFactoryListener;
import com.intellij.openapi.util.Disposer;
import com.intellij.terminal.frontend.view.TerminalKeyEvent;
import com.intellij.terminal.frontend.view.TerminalKeyEventsListener;
import com.intellij.terminal.frontend.view.TerminalView;
import org.jetbrains.plugins.terminal.view.TerminalOutputModel;

import javax.swing.SwingUtilities;
import java.awt.event.KeyEvent;
import java.util.HashMap;
import java.util.Map;

/**
 * 터미널에 친 키를 서비스로 넘긴다. 터미널 화면도 편집기지만 키를 직접 처리해서 PowerModeListener 에는 알림이 오지 않는다.
 * 터미널 플러그인이 꺼진 IDE 에서도 나머지가 돌도록 터미널 클래스는 여기서만 쓴다(META-INF/terminal.xml).
 */
public final class TerminalTyping implements EditorFactoryListener {
    private static final Map<Integer, String> KEYS = Map.of(
            KeyEvent.VK_ENTER, "Enter", KeyEvent.VK_BACK_SPACE, "Backspace", KeyEvent.VK_DELETE, "Delete", KeyEvent.VK_TAB, "Tab");

    private final Map<Editor, Disposable> connections = new HashMap<>();

    @Override
    public void editorCreated(EditorFactoryEvent event) {
        SwingUtilities.invokeLater(() -> connect(event.getEditor()));   // 터미널인지는 편집기를 만든 뒤에 표시된다
    }

    @Override
    public void editorReleased(EditorFactoryEvent event) {
        Disposable connection = connections.remove(event.getEditor());
        if (connection != null) Disposer.dispose(connection);
    }

    private void connect(Editor editor) {
        TerminalView view = editor.getUserData(TerminalView.Companion.getKEY());
        TerminalOutputModel model = editor.getUserData(TerminalOutputModel.Companion.getKEY());
        if (view == null || model == null || editor.isDisposed()) return;
        editor.putUserData(PowerModeService.TERMINAL_CARET,
                () -> editor.offsetToXY((int) model.getCursorOffset().minus(model.getStartOffset())));
        Disposable connection = () -> editor.putUserData(PowerModeService.TERMINAL_CARET, null);
        connections.put(editor, connection);                     // 터미널을 닫을 때 끊는다
        Disposer.register(PowerModeService.get(), connection);   // 플러그인을 끌 때 끊는다
        view.addKeyEventsListener(connection, new TerminalKeyEventsListener() {
            @Override
            public void afterKeyEvent(TerminalKeyEvent e) {
                // 터미널 하나에 화면이 둘(보통·전체 화면 프로그램용)이라 이 화면에 친 것만 센다
                String key = e.getOutputModel() == model ? keyOf(e.getAwtEvent()) : null;
                if (key != null) PowerModeService.get().typed(editor, key, key.equals("char") ? String.valueOf(e.getAwtEvent().getKeyChar()) : null);
            }
        });
    }

    /** 글자는 '글자 들어옴'에서, Enter·Backspace 같은 키는 '눌림'에서만 세어 한 번 친 키를 두 번 세지 않는다 */
    private static String keyOf(KeyEvent e) {
        if (e.getID() == KeyEvent.KEY_PRESSED) return KEYS.get(e.getKeyCode());
        return e.getID() == KeyEvent.KEY_TYPED && e.getKeyChar() >= ' ' && e.getKeyChar() != KeyEvent.VK_DELETE ? "char" : null;
    }
}
