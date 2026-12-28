package com.pks424.powermode;

import com.intellij.openapi.options.Configurable;
import com.intellij.openapi.ui.ComboBox;
import com.intellij.util.ui.FormBuilder;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JPanel;
import java.awt.Component;
import java.util.Map;

/** 설정 화면: Settings > Tools > Atom Power Mode */
public final class PowerModeConfigurable implements Configurable {
    private static final String NUMBER = "number";   // 캐릭터 대신 큰 숫자
    private static final Map<String, String> NAMES = Map.of(
            "cat", "고양이", "chubbyCat", "통통 치즈냥", "dog", "강아지", "perkyDog", "쫑긋 강아지", "frog", "개구리",
            "cuteFrog", "말랑 개구리", "soldier", "호두까기 병정", "penguin", "꼬마 펭귄", "bunny", "솜뭉치 토끼", NUMBER, "캐릭터 없이 큰 숫자");

    private final JCheckBox enabled = new JCheckBox("파워 모드 켜기");
    private final JCheckBox particles = new JCheckBox("커서에서 파티클 튀기");
    private final JCheckBox shake = new JCheckBox("콤보 30 부터 화면 흔들기");
    private final JCheckBox terminal = new JCheckBox("터미널에서도 켜기 (Air 대화 화면 포함)");
    private final ComboBox<String> display = new ComboBox<>();

    @Override
    public String getDisplayName() { return "Atom Power Mode"; }

    @Override
    public JComponent createComponent() {
        display.removeAllItems();
        Pet.ALL.keySet().forEach(display::addItem);
        display.addItem(NUMBER);
        display.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object id, int index, boolean selected, boolean focused) {
                return super.getListCellRendererComponent(list, NAMES.getOrDefault(String.valueOf(id), ""), index, selected, focused);
            }
        });
        return FormBuilder.createFormBuilder()
                .addComponent(enabled)
                .addComponent(particles)
                .addComponent(shake)
                .addComponent(terminal)
                .addLabeledComponent("콤보 표시:", display)
                .addComponentFillVertically(new JPanel(), 0)
                .getPanel();
    }

    private static String displayOf(PowerModeSettings s) { return s.showCharacter ? s.character : NUMBER; }

    @Override
    public boolean isModified() {
        PowerModeSettings s = PowerModeSettings.get();
        return enabled.isSelected() != s.enabled || particles.isSelected() != s.particles || shake.isSelected() != s.shake
                || terminal.isSelected() != s.terminal || !displayOf(s).equals(display.getItem());
    }

    @Override
    public void apply() {
        PowerModeSettings s = PowerModeSettings.get();
        s.enabled = enabled.isSelected();
        s.particles = particles.isSelected();
        s.shake = shake.isSelected();
        s.terminal = terminal.isSelected();
        s.showCharacter = !NUMBER.equals(display.getItem());
        if (s.showCharacter) s.character = display.getItem();
        PowerModeService.get().reset();
    }

    @Override
    public void reset() {
        PowerModeSettings s = PowerModeSettings.get();
        enabled.setSelected(s.enabled);
        particles.setSelected(s.particles);
        shake.setSelected(s.shake);
        terminal.setSelected(s.terminal);
        display.setItem(displayOf(s));
    }
}
