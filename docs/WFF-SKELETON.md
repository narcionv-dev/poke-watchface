# WFF 무대·시계 안내 — 까바(`@narcion-spec`) 이어서 손볼 때

`app/src/main/res/raw/watchface.xml` 하나가 시계 화면 전부다.
기준: **2.3.0 (versionCode 12)** — WFF v2, 코드 없는 리소스 전용 APK. 기본이 **12시간제 AM/PM**.
2.3.0 은 포켓몬을 54종에서 **96종**으로 늘리고 무리를 **여섯(16마리씩)** 으로 바꿨다.
반지름 밴드는 **126~183px**(진폭 16~22px)로 넓혔고, 숫자 **6** 의 끊긴 배를 닫아 글리프를 다시 구웠다.
2.2.3 은 시간 숫자가 위아래로 크게(왕복 22~25px) 움직이도록 `WOBBLE` 의 y 진폭만 올리고,
그만큼 하단 두 줄을 6px 내렸다.
2.2 는 2.1 의 움직임을 그대로 두고 **비율·글자·색**만 다듬은 리디자인이다
(84px 포켓몬 · 110px 시간 · 35px 날짜 · 하단 정보의 픽셀 아이콘 · 꾸미기의 도트 잔디 배경 ·
12시간제 AM/PM 과 24시간제 토글 · 꾸미기에서 켜는 24시간제).

---

## 0. 한눈에

| 항목 | 값 |
|---|---|
| 포맷 | WFF **v2** (`com.google.wear.watchface.format.version = 2`) — Wear OS 4(API 33) 이상 |
| 좌표계 | `WatchFace width="450" height="450"` · `clipShape="CIRCLE"` (기기 해상도와 무관하게 늘려 그린다) |
| 파일 | `app/src/main/res/raw/watchface.xml` **하나** |
| 그림 | `res/drawable-nodpi/` 만 읽는다 (`assets/` 는 못 읽는다) |
| 코드 | **없음** — `android:hasCode="false"`, Kotlin/Java 금지, `classes.dex` 0바이트 |
| 검증 | `java -jar wff-validator.jar 2 app/src/main/res/raw/watchface.xml` |
| 꾸미기 | `watch_face_info.xml` 의 `<Editable value="true"/>` + `watchface.xml` 의 `<UserConfigurations>` |
| 생성기 | `tools/wff_gen.py` — 포켓몬 무대(96마리) · 시간 숫자 5칸 · 하단 정보 줄은 이 스크립트가 채운다 |
| 검사기 | `tools/wff_check.py` — watchface.xml 의 식을 파이썬으로 계산해 반지름·원형 가장자리·연속성·scaleX 확인 |

미리보기 그림은 `app/src/main/res/drawable/preview.png` (450×450) 이고 `res/xml/watch_face_info.xml` 이 가리킨다.
`tools/wff_preview.py` 가 watchface.xml 과 **같은 계산**(`tools/wff_gen.py` 를 import)으로 그린 근사본이다 —
레이아웃을 바꾸면 스크립트도 같이 고쳐 다시 뽑는다.

---

## 1. 파일의 뼈대

```xml
<WatchFace width="450" height="450" clipShape="CIRCLE">
  <Metadata …/>                                   <!-- CLOCK_TYPE, PREVIEW_TIME, STEP_GOAL -->
  <UserConfigurations>                            <!-- 꾸미기: 시간 색 / 잔디 배경 / 24시간제 -->
    <ColorConfiguration id="timeColor" defaultValue="crayon"> <ColorOption …/> ×2 </ColorConfiguration>
    <BooleanConfiguration id="grassBg" defaultValue="FALSE"/>   <!-- 잔디 배경 -->
    <BooleanConfiguration id="hour24"  defaultValue="FALSE"/>   <!-- 24시간제 (기본 12시간제) -->
  </UserConfigurations>
  <BitmapFonts> crayon 29자 (숫자·기호·요일 7자·A M P) </BitmapFonts>
  <Scene backgroundColor="#ff04060b">
    PartDraw …                                    다이얼(방사형 그라데이션)
    Group grass_bg_layer  [AMBIENT alpha 0]       잔디 배경 (조건: grassBg)
    Group pokemon_stage   [AMBIENT alpha 0]       96마리 · 여섯 무리 (GENERATED)
    Group text_layer      [AMBIENT alpha 0]       날짜(요일 7갈래) + info_row (GENERATED: 날씨·배터리·걸음수)
    Group time_layer      [AMBIENT alpha 0]       시간 숫자 5칸 + 오전/오후 (GENERATED)
    Condition                                     AOD 용 정지 TimeText — 12/24 두 벌
      Compare aod_hour24 → DigitalClock hourFormat="24" / Default → hourFormat="12"
  </Scene>
</WatchFace>
```

`<!-- BEGIN GENERATED: … -->` 와 `<!-- END GENERATED: … -->` 사이는 **손으로 고치지 않는다**.
`python3 tools/wff_gen.py` 가 그 구역만 다시 채운다(나머지 구역은 그대로 둔다).

## 2. 포켓몬 무대 (84px · 96종 · 16초마다 무리 교대 · 마리마다 다른 움직임)

- 96종을 **16마리씩 여섯 무리**로 나눈다. `floor(([MINUTE]*60 + [SECOND]) / 16) % 6` 가
  0→1→2→3→4→5 를 돌아 **16초마다 다음 무리**, 96초에 96종이 한 바퀴.
- 한 마리 = `PartAnimatedImage` 한 덩어리:
  ```xml
  <PartAnimatedImage x="183" y="183" width="84" height="84" name="poke_chikorita">
    <AnimationController play="ON_VISIBLE" repeat="TRUE"/>
    <SequenceImages frameRate="4">            <!-- PNG 2장은 SequenceImages (AnimatedImages 는 AGIF/WEBP 용) -->
      <Image resource="spr_chikorita_0"/><Image resource="spr_chikorita_1"/>
    </SequenceImages>
    <Transform target="x" value="183 + (154.5286 + 18.5 * sin(rad(18 * T + 203.191))) * sin(rad(dragonite 의 각도))"/>
    <Transform target="y" value="183 - (…) * cos(rad(24 * T + 261.2114)) - (홉)"/>
    <Transform target="scaleX" value="((A·wr·cos… ·sin θ + R·θ′·cos θ) &gt; 0 ? -1.0 : 1.0)"/>
    <Transform target="angle" value="1.7896 * sin(rad(24 * T + 91.6246))"/>
  </PartAnimatedImage>
  ```
  (`T` = `([MINUTE] * 60 + [SECOND_MILLISECOND])` — 분이 바뀌어도 이어지는 연속 시간)

- **움직임 — 세 가지 역할을 섞는다** (2.0 은 모두 6°/s 같은 방향이라 회전목마처럼 보였다)
  - **로밍** (무리마다 **2마리**): θ = s·T + θ0 + Σ H·(4·|fract(T/P + q) − 0.5| − 1).
    속도는 무리마다 18·24·30°/s 이고 두 마리는 **서로 반대 방향**이다. 큰 원을 돌면서도 각도가
    ±4~10° 천천히 흔들려(주기 30·60초) 같은 자리를 똑같이 다시 지나지 않는다.
    `x` 의 각도 식이 `숫자 * ([MINUTE]…)` 로 시작하면 로밍.
  - **산책** (대부분): θ = θ0 + Σ H·(4·|fract(T/P + q) − 0.5| − 1) — 삼각파다. ±H 도를 **일정한 걸음
    속도**(4H/P, 1.5~10°/s)로 걷다가 끝에서 돌아선다. 진폭(±2~13°)·주기(5~30초)·위상이 마리마다
    다르고, 절반은 잔떨림 성분을, 셋 중 하나는 느린 두 번째 성분(주기 20·30·60초)을 더 갖는다 —
    호의 한가운데서 방향을 트는 자유로운 궤적이 된다. 진폭은 **이웃 잉크와의 여유 안에서만** 정하고,
    16마리씩 빽빽한 무리에서는 최소 ±2.2° 는 제자리에서 꼬물거린다.
  - **꼼지락**: 산책 진폭이 4° 미만인 아이. 반지름 파동과 홉이 커서 제자리에서 들썩인다.
- **반지름 파동(자유 왕복)**: 모든 아이가 `R = R0 + A·sin(rad(wr·T + pr))` 로 안팎을 크게 오간다.
  진폭 A 는 **16~22px** 로 아이마다 다르고, 파동의 중심 R0 도 밴드의 안쪽/바깥쪽 어디에 둘지가 달라
  실제 반지름은 **126~183px** 를 쓴다 — 어떤 아이는 시계 숫자 코앞(≈126px)까지 쑥 들어왔다가
  원 가장자리(≈183px)까지 나간다. 16마리씩 빽빽해 상자(84px) 모서리는 원(225)에 닿지만, 그 모서리는
  투명하고 **잉크**는 `circle_cap()` 으로 재어 가장자리 **2px** 안쪽에 머문다( tools/wff_check.py 가 잉크 네모의 가장 먼 모서리로 확인).
  글자는 앞 레이어라 숫자 앞을 지나도 가려지지 않는다.
- **홉**: `y` 에 `−A·(0.5 + 0.5·sin(rad(w·T + p)))` — 부드러운 홉 / `|sin|` 로 딱 내려앉는 홉 /
  두 성분을 곱해 두 번 튀는 홉. 높이·주기·위상이 아이마다 다르다.
- **scaleX = 실제 진행 방향**: x 의 해석적 도함수
  `vx ∝ A·wr·cos(rad(wr·T+pr))·sin θ + R·θ′·cos θ` 의 부호로 정한다
  (`θ′` = 로밍은 `s + Σ H·(4/P)·tri′`, 산책은 `Σ H·(4/P)·sign(0.5 − fract(T/P+q))`).
  **원본 스프라이트가 왼쪽을 보므로** 오른쪽으로 갈 때 `−1`, 왼쪽으로 갈 때 `+1` 이다.
- **60초 연속성**: 주파수는 모두 6°/s 의 배수, 삼각파 주기는 60의 약수, 시간식은 `[MINUTE]*60 + 초`
  → 60초·분·시 경계에서 값이 그대로 이어진다(순간이동 없음). `tools/wff_check.py` 가 0.1초 간격으로
  실제 식을 계산해 확인한다.
- **자리(kerning)**: 한 바퀴 둘레에서 각 아이의 **잉크 폭**을 빼고 남은 것을 똑같이 나눠 `gap` 으로 쓰고,
  폭의 절반씩을 차지하며 한 바퀴를 채운다. 넓은 아이 옆에는 자동으로 넓은 각도가 간다.
  그 `gap` 의 72% 안에서만 흔들리므로 **산책하는 아이끼리는 거의 겹치지 않는다**(검사 0~1%).
  겹침은 로밍 두 마리가 무리를 지나갈 때뿐이고, 로밍은 뒤 레이어라 앞 아이에게 가린다
  (`wff_check.py` 가 무리마다 겹침 비율을 보고한다).
- 스프라이트 **84×84** (48도트를 최근접 확대로), `x`·`y` 는 **상자의 좌상단**이다 — 84px 상자라
  중심(225)에서 반지름 42 를 뺀 **183** 이 기준값이다. 빼먹으면 스프라이트 중심이 궤도보다 42px
  오른쪽·아래에 놓여 무대가 치우치고 원형 클립에 잘린다(단위 테스트가 183 인지 검사한다).
- **글자와의 거리**: `wff_check.py` 는 스프라이트 잉크 네모와 **날짜·시간·날씨·걸음수 네모**의
  최소 여유를 보고한다(시간은 가장 넓은 조합 `00:00` 기준). 2.2+ 는 숫자 코앞까지 들어오는 것을
  허용하므로 이 값은 **참고 통계**다 — 글자는 `pokemon_stage` 뒤(앞 레이어)에 그려져 가려지지 않는다.

## 3. 시간 숫자 (자리별 색 + 그림책 흔들림)

- `8:32` / `12:35` 을 **다섯 조각 + 오전/오후**로 그린다: `digit_h1 · digit_h2 · colon · digit_m1 ·
  digit_m2 · ampm`.
  - 숫자 조각은 `PartText` + `Template` + `numberFormat("#", …)`:
    시 = `([CONFIGURATION.hour24] == "TRUE" ? floor([HOUR_0_23] / 10) : 1)` ·
    `([CONFIGURATION.hour24] == "TRUE" ? [HOUR_0_23] % 10 : [HOUR_1_12] % 10)`,
    분 = `floor([MINUTE] / 10)` · `[MINUTE] % 10`
  - 콜론은 `PartImage` + `tintColor` (Template 은 Parameter 가 하나는 있어야 해서 — XSD —
    글리프 그림을 그대로 놓고 색만 입힌다). **`renderMode="MASK"` 는 쓰지 않는다** — 알파 마스크로만
    쓰여 화면에 아무것도 그려지지 않는다(2.2 실기기에서 콜론이 사라진 원인).
- 색은 `[CONFIGURATION.timeColor.0..4]` — **바깥 `PartText`(숫자)·`PartImage`(콜론)의 `tintColor`** 로 준다.
  `<BitmapFont color="[CONFIGURATION…]">` 는 WFF v2 기기에서 지원되지 않아(포맷 v4부터) 숫자가 통째로
  투명해진다 — 그래서 `BitmapFont` 안쪽은 리터럴 `#ffffffff` 만 두고 tint 로 색을 입힌다.
  `ColorOption` 하나에 색을 다섯 개 두면 `N` 으로 N번째 색을 꺼낸다.
  - `crayon`(기본, 2.2 파스텔): 소프트 코랄 `#ff9a8b` · 파스텔 스카이 `#8fc7ff` · 버터 옐로 `#ffe9a3` ·
    세이지 민트 `#a8e0c0` · 소프트 라벤더 `#cbb6f5`
  - `white`: 다섯 자리 모두 크림 화이트 `#fffff6e0`
  - 자리 순서: 시 십(0) · 시 일(1) · 콜론(4) · 분 십(2) · 분 일(3)
- 글자 폭이 자리마다 달라서(1은 24px, 2는 53px …) `x` 를 **폭 계산식**으로 잡는다. 그래서 `12:35` 가
  자연스럽게 붙고, 분이 바뀌면 글자 폭만큼만 움직인다(비례폭 시계와 같다).
- **12시간제 기본 (앞자리 0 생략)**: 1~9시에는 시 십의 자리(`digit_h1`)를 `Transform target="alpha"`
  로 감추고(0~255 단위라 0), **폭도 0** 으로 쳐서 `8:32` 세 글자 + 콜론만으로 가운데(225) 정렬한다.
  `10~12`시는 `12:35` 네 글자 가운데 정렬. 꾸미기에서 **24시간제**를 켜면 `08:32` 두 자리로 돌아간다.
- **오전/오후**: 시간 오른쪽 위에 `PartText` 한 벌(`ampm`, 38px) — `<Parameter expression="[AMPM_STRING]"/>`
  가 기기 언어와 무관하게 「AM」/「PM」 두 글자를 주고, 크레파스 폰트의 `A`·`M`·`P` 글리프로 그린다.
  `x` 는 시간 합성 폭의 오른쪽 끝 + 8px 이라 시간 폭이 달라져도 붙어 다니고, 24시간제에서는
  `alpha 0` 으로 숨는다. 테두리는 진한 진초록(`#e6103312`) 3px.
- **그림책 흔들림 (INTERACTIVE 전용)**: 조각마다 `x`(±0.8~1.2px) · `y`(±11~12.6px — 한 자리가
  위아래로 **22~25px** 오르내린다) · `angle`(±2.0~2.6°) 를 저마다 다른 주기로 흔든다. 주기는 모두
  **6의 배수**(48·54·60·66·72·78·84·96·114°/s)라 60초 주기와 맞물려 분이 바뀔 때 튀지 않는다.
  숫자가 아래로 내려와도 하단 두 줄과 겹치지 않도록 날씨·걸음수 줄을 6px 내려 두었다(잉크 기준 17px 여유).
- **AOD 는 완전히 멈춘다**: `time_layer` 는 `AMBIENT alpha 0` 으로 숨고, 아래 `DigitalClock` 의
  `TimeText` 한 벌(Transform 없음, `#9c8f78`)만 남는다. 번인·배터리 보호.
  `hourFormat` 은 리터럴 enum(`12`/`24`/`SYNC_TO_DEVICE`)이라 식을 못 써서, `Condition` 으로
  **두 벌**(`h:mm` hourFormat=12 / `hh:mm` hourFormat=24)을 갈라 둔다.

## 4. 날짜 · 요일 · 상태줄 · 걸음수

- 날짜 `12.10 (목)` — `%s.%s (요일)` 에 `[MONTH]` · `[DAY]`.
- **요일은 `[DAY_OF_WEEK_S]` 를 쓰지 않는다.** 기기 언어에 따라 `목`·`목요일`·`Thu` 로 달라지기 때문.
  대신 `[DAY_OF_WEEK]`(1=일 … 7=토) + `Condition` 일곱 갈래로 우리 크레파스 글리프만 쓴다.
- 상태줄 `☀ 8°  🔋 85%` — 픽셀 아이콘(`PartImage`) + 온도·잔량. 날씨가 없으면 배터리만
  (`[WEATHER.IS_AVAILABLE]` 로 갈라 `Compare`/`Default` 두 벌).
- 걸음수 `🐾 4,520` — 발도장 아이콘 + `numberFormat("#,###")`.
- 두 줄 모두 **아이콘+숫자 묶음이 통째로 가운데(225)** 오도록 `x` 를 계산해 둔다(wff_gen.status_layout).
  숫자는 글자 상자 안에서 `align="CENTER"` 라, 온도가 `-12°` 가 되거나 잔량이 `100%` 가 되어도
  좌우 균형이 유지된다. 폭이 가장 큰 조합을 넣어도 포켓몬 잉크와 4px 이상 떨어진다.

## 5. 글자 크기·자리 (450 기준)

| 줄 | size | baseline | 비고 |
|---|---|---|---|
| 날짜 | 35 | 152 | `y=122` |
| 시간 | 110 | 267 | `y=172`, 자리별 조각 (잉크 가운데 = 225) |
| 오전/오후 | 38 | 215 | `y=172`, 시간 오른쪽 끝 + 8px, `align="START"` |
| 날씨·배터리 | 26 | 308 | `y=285`, 해 아이콘 `x=144 y=287 22×22` · 배터리 `x=226 y=291 24×14` |
| 걸음수 | 26 | 340 | `y=317`, 발도장 아이콘 `x=172 y=319 22×22` |

`size` 는 **글자 상자 높이(px)** 다. 글리프 PNG 는 97px 상자 · baseline 84px 로 정규화되어 있고
(`tools/wff_pack.py`), 그래서 baseline = `y + size × 84/97`.

## 6. 자주 쓰는 태그

| 태그 | 쓰임 | 이 파일의 예 |
|---|---|---|
| `<PartDraw>` + `<Ellipse>` + `<Fill>` | 배경 | `Fill` 안에 `<RadialGradient>` |
| `angle` 속성 (PartDraw/Group/PartImage) | 회전. **pivot 기본값 = 요소 중심** | 450×450 PartDraw 에 `angle="30"` → 중심(225,225) 기준 |
| `<Group>` | 묶어서 alpha/이동/회전 | `time_layer` 에 `Variant AMBIENT alpha=0` |
| `<Variant mode="AMBIENT" target="…" value="…"/>` | AOD 에서 속성 바꾸기 | `alpha=0` 으로 숨기기 |
| `<Transform target="x\|y\|angle\|scaleX" value="식"/>` | 식 기반 이동/회전/반전 | 위 2절 |
| `<PartAnimatedImage>` + `<SequenceImages frameRate>` | 2프레임 도트 | `play="ON_VISIBLE" repeat="TRUE"` |
| `<PartImage tintColor>` | 그림에 색 입히기 | 콜론 글리프 (`renderMode="MASK"` 는 쓰지 않는다 — 안 보인다) |
| `<PartText tintColor><Text><BitmapFont>` | 글자 + 색 | 시간 숫자 (색은 `tintColor`, `BitmapFont color` 는 리터럴만) |
| `<DigitalClock><TimeText>` | 시간 | `format="h:mm"`(12시간제) / `"hh:mm"`(24시간제), `hourFormat="12"` / `"24"` |
| `<Condition><Expressions><Compare>` | 조건부 표시 | 요일 7갈래 · 무리 4갈래 |

### 식(expression)에서 쓸 수 있는 데이터
`[SECOND_MILLISECOND]`(초.밀리초, 애니메이션용) · `[MINUTE] [SECOND] [SECONDS_IN_DAY]` ·
`[MONTH] [DAY] [DAY_OF_WEEK]`(1=일) · `[BATTERY_PERCENT]` · `[STEP_COUNT]` ·
`[WEATHER.IS_AVAILABLE] [WEATHER.TEMPERATURE]` · `[CONFIGURATION.<id>]`(BooleanConfiguration 은 `"TRUE"`/`"FALSE"` 와 비교)
함수: `round floor ceil clamp sin cos rad numberFormat("형식", x) subText(…)` 등.
연산자: `+ - * / % == ? :` (`<` 는 없다 — `>` 를 뒤집어 쓴다). 식 안의 `<`·`&` 는 CDATA 로 감싼다.

### `<Template>` 은 printf 식
```xml
<Template>%s°  %s%%<Parameter expression='numberFormat("#", [WEATHER.TEMPERATURE])'/>
              <Parameter expression='numberFormat("#", [BATTERY_PERCENT])'/></Template>
```
`%s` = 문자열, `%%` = 글자 그대로의 `%`. 숫자는 `numberFormat` 으로 문자열로 바꿔 넣는다.
`<Template>` 에는 `<Parameter>` 가 **하나 이상** 있어야 한다(글자만 있는 Template 은 검증에서 막힌다).

## 6-b. 잔디 배경 (꾸미기 토글)

`UserConfigurations` 의 `BooleanConfiguration grassBg`(기본 `FALSE`)를 켜면 `grass_bg_layer` 가 깔린다.

```xml
<BooleanConfiguration id="grassBg" displayName="@string/config_grass_bg" defaultValue="FALSE"/>
...
<Group name="grass_bg_layer" x="0" y="0" width="450" height="450">
  <Variant mode="AMBIENT" target="alpha" value="0"/>          <!-- AOD 에서는 언제나 숨김 -->
  <Condition>
    <Expressions>
      <Expression name="grass_on"><![CDATA[[CONFIGURATION.grassBg] == "TRUE"]]></Expression>
    </Expressions>
    <Compare expression="grass_on">
      <PartImage x="0" y="0" width="450" height="450"><Image resource="bg_grass_v0"/></PartImage>
    </Compare>
  </Condition>
</Group>
```

- BooleanConfiguration 은 식에서 `"TRUE"`/`"FALSE"` 문자열로 비교한다(WFF 표준).
  `UserConfigurations` 안의 선언은 자식이 없어야 한다(XSD) — 내용은 Scene 안 `Condition` 이 담당한다.
- 그림은 `python3 tools/gen_assets.py background` 로 굽는다: 150×150 도트(한 칸 3px)를 NEAREST 로
  450×450 으로 키운 **포켓몬 슬립 스타일의 밝은 연두 풀밭**이다. 위 `#7cd962` → 아래 `#4cb845`
  그라데이션에 베이어 디더를 섞어 띠가 보이지 않게 하고, 그 위에 도트 풀포기(세 갈래 잎) ·
  흰/분홍/노랑 데이지 · 옅은 잔디 결을 얹는다. 시계 한가운데(반지름 30도트)는 비워 둔다.
- 순서: 다이얼(`PartDraw`) → **잔디** → `pokemon_stage` → `text_layer` → `time_layer`.
  잔디는 포켓몬·글자보다 뒤라 무엇도 가리지 않는다.
- **가독성**: 밝은 풀밭 위에서는 흰·파스텔 글자가 묻힌다. WFF v2 에는 글자 테두리 속성이 없어서
  같은 글자를 진초록 `#99103312` 으로 네 방향(±2px, 시간 숫자는 ±3px)에 한 번씩 더 찍어 테두리로 쓴다
  (`shadow0..3_digit_*`, 날짜는 갈래마다 테두리 4 + 본 글자 1, 하단 정보도 같다). 다크 다이얼에서는
  바탕과 거의 같은 어둠이라 눈에 띄지 않으므로 조건 없이 늘 깔아 둔다 — 레이어·Condition 을 늘리지 않는다.

## 7. 그림 리소스 규칙

- 이름: **소문자·숫자·밑줄만**, 숫자로 시작 불가. (`glyph_0_v0` O, `0_v0` X, `목_v0` X)
- 글리프를 새로 넣으려면 `tools/assets-src/glyphs/` 에 원본을 두고 `python3 tools/wff_pack.py`.
- **픽셀 아이콘**(`icon_sun_v0` · `icon_battery_v0` · `icon_paw_v0`)은 글자가 아니라 `PartImage` 용이다.
  `tools/glyphs.py` 가 11×11(배터리는 12×7) 도트로 찍어 **2배 최근접 확대**해 22×22 · 24×14 px 로 저장하고,
  `wff_pack.py` 는 이들을 97px 글자 상자에 넣지 않고 원본 크기 그대로 복사한다.
  (`python3 tools/gen_assets.py icons` 로 다시 만든다.)
- `<BitmapFont>` 는 `Character name="글자" resource="그림" width="W" height="97"/>` 로 연결한다.
- 같은 숫자 다른 손글씨(v1·v2·v3)는 폰트를 더 만들어 쓴다:
  ```xml
  <BitmapFont name="crayon_alt"> <Character name="0" resource="glyph_0_v1" …/> … </BitmapFont>
  ```

## 8. 메모리 (Google Play 검사 기준)

- 활성 화면 이미지 합계 **100MB 이하**, AOD **10MB 이하**.
  지금 동시에 뜨는 것은 16마리 × 2프레임 × 84×84×4B ≈ 0.9MB + 글리프·아이콘·배경(450×450×4B ≈ 0.8MB) → 여유가 크다.
  96종을 모두 담아도 APK 는 1MB 안팎이다(2.3.0 실측 0.8MB).
- 쓰지 않는 그림은 넣지 않는다. 무리 교대는 같은 그림을 다시 쓰는 방식이라 리소스가 늘지 않는다.

## 9. 검증 순서 (PR 올리기 전)

```bash
# 1) XML 규격
java -jar wff-validator.jar 2 app/src/main/res/raw/watchface.xml

# 2) 테스트 + APK
./gradlew testDebugUnitTest assembleDebug

# 3) 코드가 없는지 · WFF 메타데이터
unzip -l app/build/outputs/apk/debug/app-debug.apk | grep classes.dex      # 아무것도 안 나와야 정상
aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk | head -8     # format.version=2

# 4) 무대 식 검사 (반지름·연속성·scaleX·겹침)
python3 tools/wff_check.py

# 5) 미리보기 갱신
python3 tools/wff_gen.py            # GENERATED 구역 다시 채우기
python3 tools/wff_preview.py        # preview.png · docs/preview.png
```

`wff-validator.jar` 는 [google/watchface](https://github.com/google/watchface) 의
`third_party/wff` 에서 `./gradlew :specification:validator:executable-jar` 로 만든다
(`specification/validator/build/libs/wff-validator.jar`).

## 10. 실기기에서 볼 것

1. **BitmapFont `size` 해석** — `size` = 글자 상자 높이(97) 기준. 글자가 크/작으면 `size` 만 조절.
2. **흔들림 크기** — 2.2.3 부터 위아래로 크게(±11~12.6px, 왕복 22~25px), 좌우·기울기는 조용히(±1px, ±2.5°).
   진폭은 `WOBBLE` 테이블에서만 고친다 — y 를 더 키우려면 하단 두 줄(`INFO_BASELINE`·`STEPS_BASELINE`)을 함께 확인한다.
3. **AOD 위치** — 대화면과 같은 좌표에 낮은 휘도로만 뒀다. 번인 방지로 옮기려면 AOD `TimeText` 의 x/y 만 바꾼다.
