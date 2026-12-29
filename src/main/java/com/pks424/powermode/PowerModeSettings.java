package com.pks424.powermode;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import com.intellij.util.xmlb.XmlSerializerUtil;

/** 저장되는 설정. 값을 바꾼 뒤에는 PowerModeService.reset() 을 불러 화면에 반영한다 */
@Service
@State(name = "AtomPowerMode", storages = @Storage("atom-power-mode.xml"))
public final class PowerModeSettings implements PersistentStateComponent<PowerModeSettings> {
    public boolean enabled = true;
    public boolean particles = true;
    public String particleShape = "square"; // 효과 이름(Effects.ALL) 또는 square·star·heart·image
    public String particleImage = "";       // image 모양일 때 쓸 그림 파일이나 폴더
    public boolean syntaxColor = false;     // true 면 친 글자의 문법 색, false 면 무지개
    public boolean keyEffects = false;      // Enter 폭죽 · Backspace 빨려 들기 · 저장 도장
    public boolean shake = true;
    public boolean terminal = true;        // 터미널에서도(Air 대화 탭 포함)
    public boolean showCombo = true;       // false 면 콤보를 세기만 하고 보이지 않는다
    public boolean showCharacter = true;   // false 면 큰 콤보 숫자
    public String character = "cat";       // characters.json 의 이름 또는 random
    public String milestoneEffect = "off"; // 50·100·200… 고비 연출: full·subtle·off
    public boolean exclamations = false;   // 콤보 10단위 감탄사
    public String exclamationLanguage = "en", exclamationStyle = "hype";   // exclamations.json 의 이름. 언어는 mixed 도 된다

    static PowerModeSettings get() { return ApplicationManager.getApplication().getService(PowerModeSettings.class); }

    @Override
    public PowerModeSettings getState() { return this; }

    @Override
    public void loadState(PowerModeSettings state) { XmlSerializerUtil.copyBean(state, this); }
}
