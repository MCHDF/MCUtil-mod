# MCUtil-mod

던전의 화면과 유물을 그리는 Minecraft 26.3용 Fabric 모드입니다. 규칙과 숫자는 Paper 플러그인
[MCUtil-26.3](https://github.com/MCHDF/MCUtil-26.3)(`util`)이 정하고, 모드는 플러그인이 보내 주는 대로 보여 줍니다.
플러그인이 없는 서버와 혼자 하는 세계에서는 아무것도 바꾸지 않습니다. 모드가 없는 사람도 같은 서버에서 예전 화면으로 함께 할 수 있습니다.

## 던전에서 바뀌는 것

| 화면 | 내용 |
| --- | --- |
| HUD | 소모품 1~4번, 피 그릇 모양의 체력, 유물(F), 은화, 웨이브 |
| 미니맵 | 탐험한 방과 파티의 위치, 그 아래 회차·층·깊이, 층이 바뀔 때의 카드 |
| 보스 체력바 | 보스 14종마다 다른 모양과 효과 |
| 공허의 여왕 | 보스방이 통째로 공허로 바뀌는 싸움. 파티 모두에게 이 모드가 있어야 나타납니다 |
| 장비창 (E) | 장비, 능력치, 파워업, 보상 가방, 나가기 |
| 상점 | 상인을 우클릭하면 열리는 창 |
| 유물 16종 | 조작과 그래픽. 그중 8종은 모드가 있어야 쓸 수 있습니다 |
| 무기 | 종류·단계·특성마다 다른 효과. 비도는 여섯 자루가 몸 둘레에 떠 있다가 날아가 박히고 되돌아옵니다 |

키는 마인크래프트 설정을 그대로 따릅니다. 소모품은 단축바 1~4번, 버리기는 버리기 키를 누른 채 1~4번, 유물은 손 바꾸기 키입니다.
연습방에서 크리에이티브 모드인 동안에는 HUD 대신 바닐라 핫바가 나오고, 유물 키를 뺀 나머지 키도 원래대로 돌아갑니다.

**흔들림 제거**는 설정 → 접근성 설정에 있습니다. 켜면 화면이 흔들리거나 기울거나 넓어지지 않고, 빛과 왜곡 효과는 그대로 남습니다.

## 요구 사항

- JDK 25
- Minecraft 26.3, Fabric Loader 0.20.1 이상, Fabric API

## 개발

```bash
./gradlew build      # 빌드 (결과물: build/libs/)
./gradlew runClient  # 개발용 클라이언트 실행
./gradlew runServer  # 개발용 서버 실행
```

버전은 `gradle.properties`에서 관리합니다. 릴리즈는 `version`을 올려 푸시한 뒤 같은 버전의 태그를 푸시하면 GitHub Actions가
빌드해서 올립니다. `v1.0.0`은 정식판, `v1.0.0-beta.1`은 시험판(Pre-release)이 됩니다. `docs/releases/<버전>.md`가 있으면 그것이
릴리즈 설명이 되고, 없으면 이전 태그 이후의 커밋 목록이 들어갑니다.

`tools/play`는 화면이 없는 컴퓨터에서 게임을 켜고, 명령을 받아 움직이고, 화면을 찍습니다. 쓸 수 있는 명령은
`src/dev/java/io/github/mchdf/mcutil/dev/Remote.java`에 있습니다.

## 구조

- `src/main`: 서버·클라이언트 공용 코드. `net/Wire`는 플러그인과 주고받는 메시지입니다.
- `src/client`: 화면
  - `gui`, `pixel`: 화면을 그리는 바탕
  - `hud`, `map`, `info`, `boss`, `gear`, `shop`: 화면별 코드
  - `fx`: 효과를 그리는 엔진 ([docs/effects.md](docs/effects.md))
  - `relic`: 유물 ([docs/relics.md](docs/relics.md))
  - `entrance`: 보스 등장 장면 ([docs/entrances.md](docs/entrances.md))
  - `queen`: 공허의 여왕과의 싸움 ([docs/queen.md](docs/queen.md))
- `src/dev`: 개발용 도구. 빌드 결과물에는 들어가지 않습니다.

`net/Wire.java`와 `net/QueenActs.java`는 플러그인의 `mod` 폴더에 있는 같은 이름의 파일과 `package` 줄만 빼고 똑같아야 합니다.
한쪽을 고치면 다른 쪽도 함께 고칩니다.
