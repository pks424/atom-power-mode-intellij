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
    public boolean shake = true;
    public boolean terminal = true;        // 터미널에서도(Air 대화 탭 포함)
    public boolean showCharacter = true;   // false 면 큰 콤보 숫자
    public String character = "cat";       // characters.json 의 이름

    static PowerModeSettings get() { return ApplicationManager.getApplication().getService(PowerModeSettings.class); }

    @Override
    public PowerModeSettings getState() { return this; }

    @Override
    public void loadState(PowerModeSettings state) { XmlSerializerUtil.copyBean(state, this); }
}
