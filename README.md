# Atom Power Mode (IntelliJ)

VS Code 확장 [atom-power-mode](https://github.com/pks424/atom-power-mode)를 IntelliJ 플러그인으로 옮긴 것이다. 코드는 Java 로 새로 썼고, 캐릭터 그림과 안무 데이터는 VS Code판에서 뽑아 쓴다.

## 되는 것

- 편집기에 키를 치면 오른쪽 위에 콤보가 쌓이고 캐릭터 10종이 콤보에 맞춰 춤춘다. 10초 동안 입력이 없으면 콤보가 끝난다. 캐릭터 대신 큰 숫자만 보거나, 랜덤으로 둘 수 있다. 랜덤이면 IDE를 켤 때마다 캐릭터가 바뀌고, 콤보가 끝나고 1분 뒤 캐릭터가 사라지고, 다시 치면 다른 캐릭터가 나온다(하나로 정해 두면 5분 뒤 사라진다).
- 커서에서 파티클이 튄다. 모양은 네모·별·하트, 벚꽃·데이지·눈·민들레·반딧불이·별똥별·불꽃놀이·비눗방울·글자 떠오르기, 내 그림 중에 고른다. 색은 무지개나 친 글자의 문법 색이다.
- 콤보 30 부터 화면이 살짝 흔들리고 100 에서 가장 세다.
- 한글은 조합 중인 글자가 바뀔 때마다 키 하나로 센다.
- 터미널에서도 나온다. Claude Code 처럼 터미널에서 도는 프로그램에 칠 때도 같다. 설정에서 끌 수 있다.
- JetBrains Air 의 대화 탭에서도 나온다. 캐릭터는 탭 오른쪽 위에 앉는다. 탭이 아닌 첫 화면과 작은 팝업 입력창에서는 나오지 않는다.

처음에는 꺼져 있고 설정에서 켜는 것:

- Enter 는 폭죽, Backspace 는 빨려 들기, 저장하면 SAVED! 도장
- 콤보 10마다 감탄사(영어·한국어·일본어·중국어, 말투 3가지)
- 콤보 50·100·200… 에서 번쩍이는 글씨

파티클의 수·크기·중력, 흔들림의 세기·시간·시작 콤보, 콤보가 끝나는 시간도 설정에서 바꾼다. 파티클은 설정 화면의 미리보기로 바로 볼 수 있다.

흰 배경 테마에서는 눈과 민들레 홀씨가 거의 안 보인다(색이 흰색에 가깝다). VS Code판의 「Claude Code 패널에서 켜기」는 없다. 터미널에서 도는 Claude Code 에는 위의 터미널 효과가 나온다.

## 설치

IntelliJ 2026.3 이상에서 쓴다.

1. Settings > Plugins > 톱니바퀴 > Install Plugin from Disk…
2. `build/distributions/atom-power-mode-intellij-0.4.0.zip` 을 고른다. 설치하기 전에 열어 둔 터미널 탭은 다시 열어야 효과가 나온다.

켜고 끄기는 Tools > Atom Power Mode, 나머지 설정은 Settings > Tools > Atom Power Mode 에 있다.

## 빌드

Java 25 가 필요하다. IntelliJ 에 들어 있는 `jbr` 폴더를 `JAVA_HOME` 으로 써도 된다. IntelliJ 설치 폴더가 `gradle.properties` 의 `ideaPath` 와 다르면 `-PideaPath=...` 로 넘긴다.

    ./gradlew buildPlugin

## 캐릭터를 다시 뽑을 때

VS Code판 `core/character.js` 의 캐릭터가 바뀌면 다시 뽑고 빌드한다. 두 저장소가 같은 폴더에 나란히 있으면 경로를 주지 않아도 된다.

    node tools/export-characters.js [character.js 경로]
