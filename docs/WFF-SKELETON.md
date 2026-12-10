# WFF 골격 안내 — 까바(`@narcion-spec`) 확장용

이 문서는 `app/src/main/res/raw/watchface.xml` 을 이어서 키울 때 필요한 것만 모은 것이다.
기준 커밋: `main` 의 **2.0-wff-base** (`versionCode 5`).

---

## 0. 한눈에

| 항목 | 값 |
|---|---|
| 포맷 | WFF **v2** (`com.google.wear.watchface.format.version = 2`) — Wear OS 4(API 33) 이상 |
| 좌표계 | `WatchFace width="450" height="450"` · `clipShape="CIRCLE"` (기기 해상도와 무관하게 늘려 그린다) |
| 파일 | `app/src/main/res/raw/watchface.xml` **하나** |
| 그림 | `res/drawable-nodpi/` 만 읽는다 (`assets/` 는 못 읽는다) |
| 코드 | **없음** — `android:hasCode="false"`, Kotlin/Java 금지, `classes.dex` 0바이트여야 한다 |
| 검증 | `java -jar wff-validator.jar 2 app/src/main/res/raw/watchface.xml` |

미리보기 그림은 `app/src/main/res/drawable/preview.png` (450×450) 이고 `res/xml/watch_face_info.xml` 이 가리킨다.
지금 그림은 `tools/wff_preview.py` 가 watchface.xml 과 같은 좌표로 그린 근사본이다 — 레이아웃을 바꾸면
이 스크립트의 숫자도 같이 고쳐 다시 뽑는다(또는 실기기 캡처로 교체).

---

## 1. 지금 파일의 뼈대

```xml
<WatchFace width="450" height="450" clipShape="CIRCLE">
  <Metadata …/>                                  <!-- CLOCK_TYPE, PREVIEW_TIME, STEP_GOAL -->
  <BitmapFonts>
    <BitmapFont name="crayon"> … Character 26개 … </BitmapFont>
  </BitmapFonts>
  <Scene backgroundColor="#ff04060b">
    PartDraw  …          다이얼(방사형 그라데이션) → 베젤 링 2줄
    Group name="index_ticks"   눈금 60칸 (PartDraw+Line, angle 로 회전)
    Group name="pokemon_stage" 포켓몬 4마리 (PartAnimatedImage + Transform 2줄)
    Group name="text_layer"    날짜/상태줄/걸음수 (AMBIENT 에서 alpha 0)
    DigitalClock               시간 (대화면용 1 + AOD용 1, TimeText 두 벌)
  </Scene>
</WatchFace>
```

## 2. 자주 쓰는 태그 (이 파일에서 실제로 쓰는 것)

| 태그 | 쓰임 | 이 파일의 예 |
|---|---|---|
| `<PartDraw>` + `<Ellipse>/<Line>` + `<Stroke>/<Fill>` | 배경·링·눈금 | `Stroke` 안에 `<RadialGradient>/<SweepGradient>` 를 넣어 색을 흐르게 |
| `angle` 속성 (PartDraw/Group/PartImage) | 회전. **pivot 기본값 = 요소 중심** | 450×450 PartDraw 를 `angle="30"` 주면 중심(225,225) 기준 30° |
| `<Group>` | 묶어서 alpha/이동/회전 | `text_layer` 에 `Variant AMBIENT alpha=0` |
| `<Variant mode="AMBIENT" target="…" value="…"/>` | AOD 에서 속성 바꾸기 | `alpha=0` 으로 숨기기 |
| `<Transform target="x|y|angle|scaleX|…" value="식"/>` | 식 기반 이동/회전 | `225 + 170 * sin(rad(6 * [SECOND_MILLISECOND]))` |
| `<PartAnimatedImage>` + `<AnimationController>` + `<SequenceImages>` | 2프레임 도트 | `play="ON_VISIBLE" repeat="TRUE" frameRate="4"` (※ `<AnimatedImages>` 는 AGIF·WEBP 한 덩어리용이고, 우리처럼 PNG 2장을 번갈아 쓰는 경우는 같은 슬롯의 `<SequenceImages>` 가 맞다) |
| `<PartImage>` | 낱장 그림 | 발자국 `glyph_foot_0` |
| `<PartText><Text><BitmapFont>` | 글자 | `Template`+`Parameter` 로 값 삽입 |
| `<DigitalClock><TimeText>` | 시간 | `format="hh:mm"`(소문자만!) `hourFormat="24"` |
| `<Condition><Expressions><Compare>` | 조건부 표시 | 날씨 없으면 배터리만 (`[WEATHER.IS_AVAILABLE]`) |

### 식(expression)에서 쓸 수 있는 데이터
`[SECOND_MILLISECOND]`(초.밀리초, 애니메이션용) · `[MONTH] [DAY] [DAY_OF_WEEK_S]` ·
`[BATTERY_PERCENT] [BATTERY_IS_LOW]` · `[STEP_COUNT] [STEP_GOAL] [STEP_PERCENT]` · `[HEART_RATE]` ·
`[WEATHER.IS_AVAILABLE] [WEATHER.TEMPERATURE] [WEATHER.CONDITION] [WEATHER.TEMPERATURE_LOW/HIGH]`(v2) ·
`[UNREAD_NOTIFICATION_COUNT]` · `[ACCELEROMETER_*]`(자이로)
함수: `round floor ceil clamp sin cos rad(numberFormat("#,###", x))` 등.

### 글자 포맷
```xml
<Template>%s°  %s%%<Parameter expression='numberFormat("#", [WEATHER.TEMPERATURE])'/><Parameter expression='numberFormat("#", [BATTERY_PERCENT])'/></Template>
```
- `Template` 은 printf 식이다. `%s` = 문자열, `%%` = 글자 그대로의 `%`.
- 숫자는 `numberFormat("형식", 값)` 으로 문자열로 바꿔 넣는다(`"#,###"` → `4,520`).
- **`<`, `>`, `&` 는 속성 안에서 `&lt; &gt; &amp;` 로**, 식은 `<Expression>` 안에서 `<![CDATA[…]]>` 로.

---

## 3. 포켓몬을 12~15마리로 늘리기 (가장 큰 남은 일)

지금은 `pokemon_stage` 안에 4마리만 있다. 한 마리 추가 = **PartAnimatedImage 한 덩어리**다.

```xml
<PartAnimatedImage x="184" y="14" width="82" height="82" name="poke_<종>">
  <AnimationController play="ON_VISIBLE" repeat="TRUE"/>
  <SequenceImages frameRate="4">
    <Image resource="spr_<종>_0"/>
    <Image resource="spr_<종>_1"/>
  </SequenceImages>
  <Transform target="x" value="225 + <R> * sin(rad(6 * [SECOND_MILLISECOND] + <PHASE>))"/>
  <Transform target="y" value="225 - <R> * cos(rad(6 * [SECOND_MILLISECOND] + <PHASE>))"/>
</PartAnimatedImage>
```

- `82×82` = 48도트 × 1.7배. 도트가 뭉개지지 않게 **정수배(1, 2)** 를 쓰거나 그대로 두는 편이 좋다.
- 무대 반지름 213, 글자 안전 타원(가로 126 · 세로 116). 스프라이트 반지름 ≈ 41 이므로
  궤도 반지름은 **155~170** 이 안전하다(가장 안쪽 155-41=114).
- 궤도를 여러 개 두려면 반지름을 170/165/160 처럼 나누고, `PHASE` 를 0/60/120/180/240/300 으로 돌린다.
- **한 마리씩 시간이 지나면 교체**하는 연출은 WFF 에 상태 저장이 없어서 식만으로는 어렵다.
  방법: `[SECOND]` 를 20~25초 주기로 나눈 값(`floor([SECOND] / 25)`)을 `Condition` 으로 비교해
  무리 A/B 를 번갈아 보여 주는 식. `Condition` 7~8개를 쓰면 "18~25초마다 절반 교체" 느낌을 낼 수 있다.
- 물리 충돌·반발은 WFF 로 옮길 수 없다. 겹침은 **궤도/위상 분리**로 푼다.

## 4. 스타일(꾸미기) 붙이기

v1.3 의 "알록달록 / 화이트" 는 `UserConfiguration` 으로 다시 만든다.

```xml
<UserConfigurations>
  <ColorConfiguration id="timeColor" defaultValue="0" displayName="@string/…">
    <ColorOption id="0" colors="#ff4e4b8f"/>
    <ColorOption id="1" colors="#fff6e0"/>
  </ColorConfiguration>
</UserConfigurations>
```
쓰는 쪽: `color="[CONFIGURATION.timeColor.0]"`.
`res/xml/watch_face_info.xml` 의 `<Editable value="true"/>` 도 같이 켜야 꾸미기 버튼이 보인다.

## 5. 그림 리소스 규칙

- 이름: **소문자·숫자·밑줄만**, 숫자로 시작 불가. (`glyph_0_v0` O, `0_v0` X, `목_v0` X)
- 글리프를 새로 넣으려면 `tools/assets-src/glyphs/` 에 원본을 두고 `python3 tools/wff_pack.py`.
  이 스크립트가 **97px 상자 · baseline 84** 로 정규화하고 `res/drawable-nodpi/` 에 넣는다.
  (글리프마다 em 이 달라서 그대로 넣으면 `°`·`.` 이 엉뚱한 높이에 붙는다.)
- `<BitmapFont>` 는 `Character name="글자" resource="그림" width="W" height="97"/>` 로 연결한다.
  `size` 는 **글자 상자 높이(px)** 로 보고 계산했다: 날짜 43 · 시간 95 · 상태줄 26 · 걸음수 32.
  실기기에서 글자가 조금 크거나 작으면 `size` 값만 바꾸면 된다(레이아웃 y 도 같이).
- 같은 숫자 다른 손글씨(v1·v2·v3)는 폰트를 더 만들어 쓴다:
  ```xml
  <BitmapFont name="crayon_alt"> <Character name="0" resource="glyph_0_v1" …/> … </BitmapFont>
  ```

## 6. 메모리 (Google Play 검사 기준)

- 활성 화면 이미지 합계 **100MB 이하**, AOD **10MB 이하**. 지금 리소스는 전부 합쳐 ~3MB 로 여유가 크다.
- 쓰지 않는 그림은 넣지 않는다. 마릿수를 늘릴 때는 **참조하는 스프라이트만** 늘어난다(리소스 전체가 로드되지 않는다).
- 글리프는 폰트에 넣은 만큼만 쓴다. 변형 폰트를 여러 개 만들면 그만큼 늘어난다.

## 7. 검증 순서 (PR 올리기 전)

```bash
# 1) XML 규격
java -jar wff-validator.jar 2 app/src/main/res/raw/watchface.xml

# 2) 테스트 + APK
./gradlew testDebugUnitTest assembleDebug

# 3) 코드가 없는지 · WFF 메타데이터 · 서명
unzip -l app/build/outputs/apk/debug/app-debug.apk | grep classes.dex      # 아무것도 안 나와야 정상
aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk | head -8     # format.version=2
apksigner verify --print-certs app/build/outputs/apk/debug/app-debug.apk   # 8e5232fe…

# 4) 미리보기 갱신
python3 tools/wff_preview.py
```

`wff-validator.jar` 는 [google/watchface](https://github.com/google/watchface) 의
`third_party/wff` 에서 `./gradlew :specification:validator:executable-jar` 로 만든다.

## 8. 아직 확인하지 못한 것 (실기기에서 볼 것)

1. **BitmapFont `size` 해석** — 이 파일은 `size` = 글자 상자 높이(97) 기준으로 잡았다.
   실기기에서 글자가 크/작으면 `size` 만 조절(95·43·26·32).
2. **`[DAY_OF_WEEK_S]` 한국어 값** — `목` 한 글자로 오는 것을 전제로 글리프를 넣었다.
   `목요일` 처럼 오면 `요` 글리프를 추가하거나 `[DAY_OF_WEEK]`(1~7) + `Condition` 으로 바꾼다.
3. **AOD 시간 위치** — 대화면과 같은 좌표에 낮은 휘도로만 뒀다. 번인 방지로 위치를 조금 옮기려면
   AOD 용 `TimeText` 의 x/y 만 바꾼다.
