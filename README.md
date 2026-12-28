# Atom Power Mode (IntelliJ)

VS Code 확장 [atom-power-mode](https://github.com/pks424/atom-power-mode)를 IntelliJ 플러그인으로 옮긴 것이다. 코드는 Java 로 새로 썼고, 캐릭터 그림과 안무 데이터는 VS Code판에서 뽑아 쓴다.

## 되는 것

- 편집기에 키를 치면 오른쪽 위에 콤보가 쌓이고 캐릭터 9종이 콤보에 맞춰 춤춘다. 10초 동안 입력이 없으면 콤보가 끝난다.
- 커서에서 네모 파티클이 튄다.
- 콤보 30 부터 화면이 살짝 흔들리고 100 에서 가장 세다.
- 한글은 조합 중인 글자가 바뀔 때마다 키 하나로 센다.
- JetBrains Air 의 대화 입력창에서도 나온다. 캐릭터는 입력 상자 위 오른쪽에 앉고, 위에 자리가 없는 작은 팝업 입력창에서는 파티클만 튄다.

VS Code판에 있는 다른 파티클 모양, 타자 효과, 감탄사, 저장 도장은 아직 없다. 터미널에서는 동작하지 않는다.

## 설치

IntelliJ 2026.3 이상에서 쓴다.

1. Settings > Plugins > 톱니바퀴 > Install Plugin from Disk…
2. `build/distributions/atom-power-mode-intellij-0.2.0.zip` 을 고른다.

켜고 끄기는 Tools > Atom Power Mode, 캐릭터·파티클·흔들림 설정은 Settings > Tools > Atom Power Mode 에 있다.

## 빌드

Java 25 가 필요하다. IntelliJ 에 들어 있는 `jbr` 폴더를 `JAVA_HOME` 으로 써도 된다. IntelliJ 설치 폴더가 `gradle.properties` 의 `ideaPath` 와 다르면 `-PideaPath=...` 로 넘긴다.

    ./gradlew buildPlugin

## 캐릭터를 다시 뽑을 때

VS Code판 `core/character.js` 의 캐릭터가 바뀌면 다시 뽑고 빌드한다. 두 저장소가 같은 폴더에 나란히 있으면 경로를 주지 않아도 된다.

    node tools/export-characters.js [character.js 경로]
