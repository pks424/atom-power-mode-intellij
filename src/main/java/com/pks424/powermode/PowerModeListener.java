package com.pks424.powermode;

import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.AnActionResult;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.actionSystem.DataContext;
import com.intellij.openapi.actionSystem.ex.AnActionListener;
import com.intellij.openapi.editor.event.EditorFactoryEvent;
import com.intellij.openapi.editor.event.EditorFactoryListener;

import java.awt.EventQueue;
import java.awt.event.InputMethodEvent;
import java.util.Map;

/** IntelliJ 가 알려 주는 입력을 서비스로 넘긴다. 일반 글자는 타자 알림으로, Enter·Backspace 같은 키는 동작(액션) 알림으로 온다 */
public final class PowerModeListener implements AnActionListener, EditorFactoryListener {
    private static final Map<String, String> KEYS = Map.of(
            "EditorEnter", "Enter", "EditorStartNewLine", "Enter", "Air.Chat.Prompt.NewLine", "Enter",
            "EditorChooseLookupItem", "Enter", "EditorChooseLookupItemReplace", "Tab",   // 자동완성 고르기
            "EditorBackSpace", "Backspace", "EditorDelete", "Delete", "EditorTab", "Tab");

    @Override
    public void afterEditorTyping(char c, DataContext context) {
        // 한글이 확정될 때도 여기로 오지만 그 키는 서비스가 조합 이벤트에서 이미 셌다
        if (EventQueue.getCurrentEvent() instanceof InputMethodEvent) return;
        PowerModeService.get().typed(CommonDataKeys.EDITOR.getData(context), "char", String.valueOf(c));
    }

    @Override
    public void afterActionPerformed(AnAction action, AnActionEvent event, AnActionResult result) {
        String id = ActionManager.getInstance().getId(action);
        if (id == null || !result.isPerformed()) return;
        if (id.equals("SaveAll") || id.equals("SaveDocument")) PowerModeService.get().saved(event.getData(CommonDataKeys.EDITOR));
        String key = KEYS.get(id);
        if (key != null) PowerModeService.get().typed(event.getData(CommonDataKeys.EDITOR), key);
    }

    @Override
    public void editorCreated(EditorFactoryEvent event) {
        PowerModeService.get();   // 첫 글자가 한글이어도 받도록 미리 깨워 둔다
    }

    @Override
    public void editorReleased(EditorFactoryEvent event) {
        PowerModeService.get().editorClosed(event.getEditor());
    }
}
