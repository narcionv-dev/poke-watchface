# WFF 무대·시계 안내 — 까바(`@narcion-spec`) 이어서 손볼 때

`app/src/main/res/raw/watchface.xml` 하나가 시계 화면 전부다.
기준: **2.0 (versionCode 6)** — WFF v2, 코드 없는 리소스 전용 APK.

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
| 생성기 | `tools/wff_gen.py` — 포켓몬 무대(54마리)와 시간 숫자 5칸은 이 스크립트가 채운다 |

미리보기 그림은 `app/src/main/res/drawable/preview.png` (450×450) 이고 `res/xml/watch_face_info.xml` 이 가리킨다.
`tools/wff_preview.py` 가 watchface.xml 과 **같은 계산**(`tools/wff_gen.py` 를 import)으로 그린 근사본이다 —
레이아웃을 바꾸면 스크립트도 같이 고쳐 다시 뽑는다.

---

## 1. 파일의 뼈대

```xml
<WatchFace width="450" height="450" clipShape="CIRCLE">
  <Metadata …/>                                   <!-- CLOCK_TYPE, PREVIEW_TIME, STEP_GOAL -->
  <UserConfigurations>                            <!-- 시간 숫자 색: 알록달록 / 화이트 -->
    <ColorConfiguration id="timeColor" defaultValue="crayon"> <ColorOption …/> ×2 </ColorConfiguration>
  </UserConfigurations>
  <BitmapFonts> crayon 26자 </BitmapFonts>
  <Scene backgroundColor="#ff04060b">
    PartDraw …                                    다이얼(방사형 그라데이션) → 베젤 링 2줄
    Group index_ticks                             눈금 60칸 (AOD 에서 alpha 120)
    Group pokemon_stage   [AMBIENT alpha 0]       54마리 · 네 무리 (GENERATED)
    Group text_layer      [AMBIENT alpha 0]       날짜(요일 7갈래) · 날씨/배터리 · 걸음수
    Group time_layer      [AMBIENT alpha 0]       시간 숫자 5칸 (GENERATED)
    DigitalClock                                  AOD 용 정지 TimeText 한 벌
  </Scene>
</WatchFace>
```

`<!-- BEGIN GENERATED: … -->` 와 `<!-- END GENERATED: … -->` 사이는 **손으로 고치지 않는다**.
`python3 tools/wff_gen.py` 가 그 구역만 다시 채운다(나머지 구역은 그대로 둔다).

## 2. 포켓몬 무대 (54종 · 20초마다 무리 교대)

- 54종을 **14 · 14 · 13 · 13마리** 네 무리로 나눈다. `floor(([MINUTE]*60 + [SECOND]) / 20) % 4` 가
  0→1→2→3 을 돌아 **20초마다 다음 무리**, 80초에 54종이 한 바퀴.
- 한 마리 = `PartAnimatedImage` 한 덩어리:
  ```xml
  <PartAnimatedImage x="184" y="14" width="82" height="82" name="poke_pikachu">
    <AnimationController play="ON_VISIBLE" repeat="TRUE"/>
    <SequenceImages frameRate="4">            <!-- PNG 2장은 SequenceImages (AnimatedImages 는 AGIF/WEBP 용) -->
      <Image resource="spr_pikachu_0"/><Image resource="spr_pikachu_1"/>
    </SequenceImages>
    <Transform target="x" value="184 + 170 * sin(rad(6 * [SECOND_MILLISECOND] + 0))"/>
    <Transform target="y" value="184 - 170 * cos(rad(6 * [SECOND_MILLISECOND] + 0))
                                    - 4.5 * (0.5 + 0.5 * sin(rad(150 * [SECOND_MILLISECOND] + 137)))"/>
    <Transform target="scaleX" value="2 * floor(cos(rad(6 * [SECOND_MILLISECOND] + 0)) + 1) - 1"/>
  </PartAnimatedImage>
  ```
  - `x/y` = 원 궤도(6°/s → 60초에 한 바퀴), `y` 의 두 번째 항 = 홉(2.4초 주기, 0~4.5px)
  - **`x/y` 는 상자의 좌상단**이다(WFF 규격). 82px 상자라 중심(225)에서 반지름 41 을 뺀 **184** 가
    기준값이다 — 빼먹으면 스프라이트 중심이 궤도보다 41px 오른쪽·아래에 놓여 무대가 치우치고
    원형 클립에 잘린다(단위 테스트가 184 인지 검사한다). 시간 숫자도 같은 이유로 상자 폭/2 를 뺐다.
  - `scaleX` = 진행 방향이 오른쪽이면 +1, 왼쪽이면 −1 (좌우 반전)
- **겹치지 않게 하는 방법**: WFF 에는 충돌 계산이 없다. 그래서 자리를 미리 정한다.
  - 한 바퀴 둘레(2πR)에서 각 아이의 **잉크 폭**을 빼고 남은 것을 똑같이 나눠 `gap` 으로 쓰고,
    폭의 절반씩을 차지하며 한 바퀴를 채운다(**kerning**). 넓은 아이 옆에는 자동으로 넓은 각도가 간다.
  - 폭이 55px 을 넘는 아이(lugia 77px 등)는 날개가 옆으로 뻗어서 **폭만큼(최대 +22px) 각도를 더** 준다.
  - 궤도는 바깥 170 / 안쪽 166 두 줄을 번갈아 쓴다(둘 다 지시 범위 155~170).
  - 계산으로 확인했다: 0.5초 간격 · 네 무리 전부에서 **겹치는 픽셀 0**.
- 스프라이트 82×82 (48도트 × 1.7). 글자 안전 타원(가로 126 · 세로 116)은 침범하지 않는다
  (안쪽 궤도 166 − 상자 반지름 41 = 125 … 잉크 기준으로는 20px 이상 여유).
- 참고: 같은 방향·같은 속도라 무리끼리 상대 위치가 변하지 않는다. 무리마다 속도를 다르게 주면
  시간이 지나며 서로 부딫히므로, 속도를 바꾸려면 자리 계산(`stage_slots`)도 같이 손봐야 한다.

## 3. 시간 숫자 (자리별 색 + 그림책 흔들림)

- `12:35` 를 **다섯 조각**으로 그린다: `digit_h1 · digit_h2 · colon · digit_m1 · digit_m2`.
  - 숫자 조각은 `PartText` + `Template` + `numberFormat("#", …)`:
    `floor([HOUR_0_23] / 10)` · `[HOUR_0_23] % 10` · `floor([MINUTE] / 10)` · `[MINUTE] % 10`
  - 콜론은 `PartImage` + `renderMode="MASK"` + `tintColor` (Template 은 Parameter 가 하나는
    있어야 해서 — XSD — 글리프 그림을 마스크로 써서 색만 입힌다).
- 색은 `[CONFIGURATION.timeColor.0..4]`. `ColorOption` 하나에 색을 다섯 개 두면 `N` 으로 N번째 색을 꺼낸다.
  - `crayon`(기본): 코랄 `#f28a7a` · 하늘 `#82ccff` · 노랑 `#ffe07d` · 민트 `#8ff0c4` · 연보라 `#c9a6ff`
  - `white`: 다섯 자리 모두 크림 화이트 `#fffff6e0`
  - 자리 순서: 시 십(0) · 시 일(1) · 콜론(4) · 분 십(2) · 분 일(3)
- 글자 폭이 자리마다 달라서(1은 24px, 2는 53px …) `x` 를 **폭 계산식**으로 잡는다. 그래서 `12:35` 가
  자연스럽게 붙고, 분이 바뀌면 글자 폭만큼만 움직인다(비례폭 시계와 같다).
- **그림책 흔들림 (INTERACTIVE 전용)**: 조각마다 `x`(±0.8~1.2px) · `y`(±1.6~2.4px) ·
  `angle`(±2.0~2.6°) 를 저마다 다른 주기로 흔든다. 주기는 모두 **6의 배수**(48·54·60·66·72·78·84·96·114°/s)
  라 60초 주기와 맞물려 분이 바뀔 때 튀지 않는다.
- **AOD 는 완전히 멈춘다**: `time_layer` 는 `AMBIENT alpha 0` 으로 숨고, 아래 `DigitalClock` 의
  `TimeText` 한 벌(Transform 없음, `#9c8f78`)만 남는다. 번인·배터리 보호.

## 4. 날짜 · 요일 · 상태줄 · 걸음수

- 날짜 `12.10 (목)` — `%s.%s (요일)` 에 `[MONTH]` · `[DAY]`.
- **요일은 `[DAY_OF_WEEK_S]` 를 쓰지 않는다.** 기기 언어에 따라 `목`·`목요일`·`Thu` 로 달라지기 때문.
  대신 `[DAY_OF_WEEK]`(1=일 … 7=토) + `Condition` 일곱 갈래로 우리 크레파스 글리프만 쓴다.
- 상태줄 `8°  85%` — 날씨가 있으면 온도+배터리, 없으면 배터리만(`[WEATHER.IS_AVAILABLE]`).
- 걸음수 `👣 4,520` — 발자국은 아이콘이라 `PartImage`, 숫자는 `numberFormat("#,###")`.

## 5. 글자 크기·자리 (450 기준)

| 줄 | size | baseline | 비고 |
|---|---|---|---|
| 날짜 | 43 | 148.5 | `y=111` |
| 시간 | 95 | 249.3 | `y=167`, 자리별 조각 |
| 상태줄 | 26 | 291.6 | `y=269` |
| 걸음수 | 32 | 332.1 | 발자국 아이콘 `x=171 y=297 28×39` |

`size` 는 **글자 상자 높이(px)** 다. 글리프 PNG 는 97px 상자 · baseline 84px 로 정규화되어 있고
(`tools/wff_pack.py`), 그래서 baseline = `y + size × 84/97`.

## 6. 자주 쓰는 태그

| 태그 | 쓰임 | 이 파일의 예 |
|---|---|---|
| `<PartDraw>` + `<Ellipse>/<Line>` + `<Stroke>` | 배경·링·눈금 | `Stroke` 안에 `<RadialGradient>/<SweepGradient>` |
| `angle` 속성 (PartDraw/Group/PartImage) | 회전. **pivot 기본값 = 요소 중심** | 450×450 PartDraw 에 `angle="30"` → 중심(225,225) 기준 |
| `<Group>` | 묶어서 alpha/이동/회전 | `time_layer` 에 `Variant AMBIENT alpha=0` |
| `<Variant mode="AMBIENT" target="…" value="…"/>` | AOD 에서 속성 바꾸기 | `alpha=0` 으로 숨기기 |
| `<Transform target="x\|y\|angle\|scaleX" value="식"/>` | 식 기반 이동/회전/반전 | 위 2절 |
| `<PartAnimatedImage>` + `<SequenceImages frameRate>` | 2프레임 도트 | `play="ON_VISIBLE" repeat="TRUE"` |
| `<PartImage renderMode="MASK" tintColor>` | 그림에 색 입히기 | 콜론 글리프 |
| `<PartText><Text><BitmapFont>` | 글자 | `Template`+`Parameter` |
| `<DigitalClock><TimeText>` | 시간 | `format="hh:mm"`(소문자만) `hourFormat="24"` |
| `<Condition><Expressions><Compare>` | 조건부 표시 | 요일 7갈래 · 무리 4갈래 |

### 식(expression)에서 쓸 수 있는 데이터
`[SECOND_MILLISECOND]`(초.밀리초, 애니메이션용) · `[MINUTE] [SECOND] [SECONDS_IN_DAY]` ·
`[MONTH] [DAY] [DAY_OF_WEEK]`(1=일) · `[BATTERY_PERCENT]` · `[STEP_COUNT]` ·
`[WEATHER.IS_AVAILABLE] [WEATHER.TEMPERATURE]`
함수: `round floor ceil clamp sin cos rad numberFormat("형식", x) subText(…)` 등.
연산자: `+ - * / % == ? :` (`<` 는 없다 — `>` 를 뒤집어 쓴다). 식 안의 `<`·`&` 는 CDATA 로 감싼다.

### `<Template>` 은 printf 식
```xml
<Template>%s°  %s%%<Parameter expression='numberFormat("#", [WEATHER.TEMPERATURE])'/>
              <Parameter expression='numberFormat("#", [BATTERY_PERCENT])'/></Template>
```
`%s` = 문자열, `%%` = 글자 그대로의 `%`. 숫자는 `numberFormat` 으로 문자열로 바꿔 넣는다.
`<Template>` 에는 `<Parameter>` 가 **하나 이상** 있어야 한다(글자만 있는 Template 은 검증에서 막힌다).

## 7. 그림 리소스 규칙

- 이름: **소문자·숫자·밑줄만**, 숫자로 시작 불가. (`glyph_0_v0` O, `0_v0` X, `목_v0` X)
- 글리프를 새로 넣으려면 `tools/assets-src/glyphs/` 에 원본을 두고 `python3 tools/wff_pack.py`.
- `<BitmapFont>` 는 `Character name="글자" resource="그림" width="W" height="97"/>` 로 연결한다.
- 같은 숫자 다른 손글씨(v1·v2·v3)는 폰트를 더 만들어 쓴다:
  ```xml
  <BitmapFont name="crayon_alt"> <Character name="0" resource="glyph_0_v1" …/> … </BitmapFont>
  ```

## 8. 메모리 (Google Play 검사 기준)

- 활성 화면 이미지 합계 **100MB 이하**, AOD **10MB 이하**.
  지금 동시에 뜨는 것은 14마리 × 2프레임 × 82×82×4B ≈ 0.75MB + 글리프 → 여유가 크다.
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

# 4) 미리보기 갱신
python3 tools/wff_gen.py            # GENERATED 구역 다시 채우기
python3 tools/wff_preview.py        # preview.png · docs/preview.png
```

`wff-validator.jar` 는 [google/watchface](https://github.com/google/watchface) 의
`third_party/wff` 에서 `./gradlew :specification:validator:executable-jar` 로 만든다
(`specification/validator/build/libs/wff-validator.jar`).

## 10. 실기기에서 볼 것

1. **BitmapFont `size` 해석** — `size` = 글자 상자 높이(97) 기준. 글자가 크/작으면 `size` 만 조절.
2. **흔들림 속도** — 지금은 눈에 거슬리지 않을 만큼(±2px, ±2.5°). 더 조용하게 하려면 `WOBBLE` 진폭만 낮춘다.
3. **AOD 위치** — 대화면과 같은 좌표에 낮은 휘도로만 뒀다. 번인 방지로 옮기려면 AOD `TimeText` 의 x/y 만 바꾼다.
