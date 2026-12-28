package com.pks424.powermode;

import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.ToggleAction;
import com.intellij.openapi.project.DumbAware;

/** Tools 메뉴의 켜기/끄기. Keymap 에서 단축키를 줄 수 있다 */
public final class TogglePowerModeAction extends ToggleAction implements DumbAware {
    @Override
    public ActionUpdateThread getActionUpdateThread() { return ActionUpdateThread.BGT; }

    @Override
    public boolean isSelected(AnActionEvent e) { return PowerModeSettings.get().enabled; }

    @Override
    public void setSelected(AnActionEvent e, boolean on) {
        PowerModeSettings.get().enabled = on;
        PowerModeService.get().reset();
    }
}
