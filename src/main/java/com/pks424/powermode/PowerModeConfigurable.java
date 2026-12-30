package com.pks424.powermode;

import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory;
import com.intellij.openapi.options.Configurable;
import com.intellij.openapi.ui.ComboBox;
import com.intellij.openapi.ui.TextFieldWithBrowseButton;
import com.intellij.ui.TitledSeparator;
import com.intellij.util.ui.FormBuilder;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.text.DefaultFormatter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** 설정 화면: Settings > Tools > Atom Power Mode */
public final class PowerModeConfigurable implements Configurable {
    private static final String NUMBER = "number", NONE = "none";   // 캐릭터 대신 큰 숫자 · 아무것도 안 보임
    private static final Map<String, String> SHAPES = names(
            "square", "네모 (기본)", "star", "별 ★", "heart", "하트 ♥",
            "sakura", "효과 · 벚꽃잎", "daisy", "효과 · 데이지", "snow", "효과 · 눈송이", "dandelion", "효과 · 민들레 홀씨",
            "firefly", "효과 · 반딧불이", "meteor", "효과 · 별똥별", "fireworks", "효과 · 불꽃놀이", "bubble", "효과 · 비눗방울",
            "floatchar", "효과 · 글자 떠오르기", "image", "내 그림");
    private static final Map<String, String> COLORS = names("rainbow", "무지개", "syntax", "친 글자의 문법 색 (코드 편집기만)");
    private static final Map<String, String> DISPLAYS = names(
            "cat", "고양이", "chubbyCat", "통통 치즈냥", "dog", "강아지", "perkyDog", "쫑긋 강아지", "frog", "개구리",
            "cuteFrog", "말랑 개구리", "soldier", "호두까기 병정", "penguin", "꼬마 펭귄", "bunny", "솜뭉치 토끼",
            "rex", "아기 티라노 (불 뿜기)",
            "random", "랜덤 (IDE를 켤 때, 1분 넘게 쉬었다 칠 때 바뀜)", NUMBER, "캐릭터 없이 큰 숫자", NONE, "표시 안 함");
    private static final Map<String, String> MILESTONES = names("off", "끔",
            "subtle", "작게: 콤보 표시 아래에 작은 글씨", "full", "크게: 테두리가 번쩍이고 가운데에 큰 글씨");
    private static final Map<String, String> LANGUAGES = names("en", "영어", "ko", "한국어", "ja", "일본어", "zh", "중국어", "mixed", "네 언어 섞기");
    private static final Map<String, String> STYLES = names(
            "polite", "점잖은 (훌륭합니다 / Well done.)", "hype", "인싸 (대박! / Super!)", "hip", "힙한 (오히려 좋아! / No cap!)");

    /** 설정 하나: 화면에 보이는 값 · 저장된 값 · 화면에 넣기 · 저장하기 */
    private record Item<T>(Supplier<T> shown, Function<PowerModeSettings, T> saved, Consumer<T> show, BiConsumer<PowerModeSettings, T> save) {
        boolean isModified(PowerModeSettings s) { return !shown.get().equals(saved.apply(s)); }
        void apply(PowerModeSettings s) { save.accept(s, shown.get()); }
        void reset(PowerModeSettings s) { show.accept(saved.apply(s)); }
    }

    private final List<Item<?>> items = new ArrayList<>();

    private final JCheckBox enabled = check("파워 모드 켜기", s -> s.enabled, (s, v) -> s.enabled = v);
    private final JCheckBox particles = check("커서에서 파티클 튀기", s -> s.particles, (s, v) -> s.particles = v);
    private final ComboBox<String> shape = choice(SHAPES, s -> s.particleShape, (s, v) -> s.particleShape = v);
    private final TextFieldWithBrowseButton image = new TextFieldWithBrowseButton();
    private final ComboBox<String> color = choice(COLORS, s -> s.syntaxColor ? "syntax" : "rainbow", (s, v) -> s.syntaxColor = v.equals("syntax"));
    private final JLabel pictureNote = new JLabel(" ");
    private final JSpinner count = number(12, 1, 60, 1, s -> s.particleCount, (s, v) -> s.particleCount = v.intValue());
    private final JSpinner size = number(3.5, 1.0, 12.0, 0.5, s -> s.particleSize, (s, v) -> s.particleSize = v.doubleValue());
    private final JSpinner gravity = number(0.12, 0.0, 1.0, 0.02, s -> s.gravity, (s, v) -> s.gravity = v.doubleValue());
    private final JSpinner max = number(500, 50, 3000, 50, s -> s.maxParticles, (s, v) -> s.maxParticles = v.intValue());
    private final JCheckBox keyEffects = check("키마다 다른 효과: Enter 폭죽, Backspace 빨려 들기, 저장하면 SAVED! 도장 (도장은 코드 편집기만)",
            s -> s.keyEffects, (s, v) -> s.keyEffects = v);
    private final JCheckBox shake = check("화면 흔들기", s -> s.shake, (s, v) -> s.shake = v);
    private final JSpinner shakeFrom = number(30, 0, 1000, 10, s -> s.shakeFrom, (s, v) -> s.shakeFrom = v.intValue());
    private final JSpinner intensity = number(3.0, 0.0, 20.0, 0.5, s -> s.shakeIntensity, (s, v) -> s.shakeIntensity = v.doubleValue());
    private final JSpinner duration = number(90, 0, 1000, 10, s -> s.shakeDuration, (s, v) -> s.shakeDuration = v.intValue());
    private final JCheckBox terminal = check("터미널에서도 켜기 (Air 대화 화면 포함)", s -> s.terminal, (s, v) -> s.terminal = v);
    private final ComboBox<String> display = choice(DISPLAYS, s -> !s.showCombo ? NONE : s.showCharacter ? s.character : NUMBER, (s, v) -> {
        s.showCombo = !v.equals(NONE);
        s.showCharacter = !v.equals(NUMBER);
        if (s.showCombo && s.showCharacter) s.character = v;
    });
    private final JSpinner timeout = number(10, 0, 120, 1, s -> s.comboTimeout, (s, v) -> s.comboTimeout = v.intValue());
    private final JSpinner threshold = number(0, 0, 1000, 10, s -> s.activationThreshold, (s, v) -> s.activationThreshold = v.intValue());
    private final ComboBox<String> milestone = choice(MILESTONES, s -> s.milestoneEffect, (s, v) -> s.milestoneEffect = v);
    private final JCheckBox exclamations = check("콤보 10마다 감탄사 띄우기", s -> s.exclamations, (s, v) -> s.exclamations = v);
    private final ComboBox<String> language = choice(LANGUAGES, s -> s.exclamationLanguage, (s, v) -> s.exclamationLanguage = v);
    private final ComboBox<String> style = choice(STYLES, s -> s.exclamationStyle, (s, v) -> s.exclamationStyle = v);

    public PowerModeConfigurable() {
        items.add(new Item<>(image::getText, s -> s.particleImage, image::setText, (s, v) -> s.particleImage = v));
        image.addBrowseFolderListener(null, FileChooserDescriptorFactory.singleFileOrDir());
        shape.addActionListener(e -> image.setEnabled("image".equals(shape.getItem())));
    }

    @Override
    public String getDisplayName() { return "Atom Power Mode"; }

    @Override
    public JComponent createComponent() {
        return FormBuilder.createFormBuilder()
                .addComponent(enabled)
                .addComponent(terminal)
                .addComponent(new TitledSeparator("파티클"))
                .addComponent(new Preview(this::draft, pictureNote))
                .addComponent(particles)
                .addLabeledComponent("모양:", shape)
                .addLabeledComponent("그림 파일이나 폴더:", image)
                .addComponentToRightColumn(pictureNote)
                .addLabeledComponent("색:", color)
                .addComponent(keyEffects)
                .addLabeledComponent("키 하나에 튀는 수 (네모·별·하트):", left(count))
                .addLabeledComponent("크기:", left(size))
                .addLabeledComponent("중력 (네모·별·하트·그림):", left(gravity))
                .addLabeledComponent("동시에 떠 있는 최대 수:", left(max))
                .addComponent(new TitledSeparator("화면 흔들림"))
                .addComponent(shake)
                .addLabeledComponent("흔들리기 시작하는 콤보 (0 = 늘):", left(shakeFrom))
                .addLabeledComponent("세기 (px):", left(intensity))
                .addLabeledComponent("한 번 흔들리는 시간 (밀리초):", left(duration))
                .addComponent(new TitledSeparator("콤보"))
                .addLabeledComponent("콤보 표시:", display)
                .addLabeledComponent("콤보가 끝나는 시간 (초, 0 = 안 끝남):", left(timeout))
                .addLabeledComponent("파티클·흔들림을 시작할 콤보:", left(threshold))
                .addLabeledComponent("50·100·200… 콤보 연출:", milestone)
                .addComponent(exclamations)
                .addLabeledComponent("감탄사 언어:", language)
                .addLabeledComponent("감탄사 말투:", style)
                .addComponentFillVertically(new JPanel(), 0)
                .getPanel();
    }

    // ---------- 설정 하나를 화면 부품에 잇기 ----------
    private JCheckBox check(String label, Function<PowerModeSettings, Boolean> saved, BiConsumer<PowerModeSettings, Boolean> save) {
        JCheckBox box = new JCheckBox(label);
        items.add(new Item<>(box::isSelected, saved, box::setSelected, save));
        return box;
    }

    /** names 는 저장되는 값 → 화면에 보일 이름 */
    private ComboBox<String> choice(Map<String, String> names, Function<PowerModeSettings, String> saved, BiConsumer<PowerModeSettings, String> save) {
        ComboBox<String> box = new ComboBox<>(names.keySet().toArray(new String[0]));
        box.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object id, int index, boolean selected, boolean focused) {
                return super.getListCellRendererComponent(list, names.getOrDefault(String.valueOf(id), ""), index, selected, focused);
            }
        });
        items.add(new Item<>(box::getItem, saved, box::setItem, save));
        return box;
    }

    private JSpinner number(Number value, Comparable<?> min, Comparable<?> max, Number step,
                            Function<PowerModeSettings, Number> saved, BiConsumer<PowerModeSettings, Number> save) {
        JSpinner box = new JSpinner(new SpinnerNumberModel(value, min, max, step));
        JFormattedTextField field = ((JSpinner.DefaultEditor) box.getEditor()).getTextField();
        ((DefaultFormatter) field.getFormatter()).setCommitsOnValidEdit(true);   // 타이핑하는 대로 값이 되게. 아니면 칸을 벗어나야 바뀐다
        items.add(new Item<>(() -> (Number) box.getValue(), saved, box::setValue, save));
        return box;
    }

    /** 숫자 칸이 화면 폭만큼 늘어나지 않게 왼쪽에 붙인다 */
    private static JPanel left(JComponent c) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.add(c, BorderLayout.WEST);
        return panel;
    }

    /** 화면에 보이는 값 그대로의 설정(아직 저장하지 않은 것) */
    private PowerModeSettings draft() {
        PowerModeSettings s = new PowerModeSettings();
        items.forEach(i -> i.apply(s));
        return s;
    }

    private static Map<String, String> names(String... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) map.put(pairs[i], pairs[i + 1]);
        return map;
    }

    @Override
    public boolean isModified() { return items.stream().anyMatch(i -> i.isModified(PowerModeSettings.get())); }

    @Override
    public void apply() {
        items.forEach(i -> i.apply(PowerModeSettings.get()));
        PowerModeService.get().reset();
    }

    @Override
    public void reset() { items.forEach(i -> i.reset(PowerModeSettings.get())); }
}
