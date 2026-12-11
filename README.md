# ⌚ 포켓몬 러닝 — 갤럭시워치5 워치페이스 (WFF)

[![Build](https://github.com/narcionv-dev/poke-watchface/actions/workflows/build.yml/badge.svg)](https://github.com/narcionv-dev/poke-watchface/actions/workflows/build.yml)

크레파스 손글씨 시계와 1·2세대 포켓몬 96종이 뛰어다니는 Wear OS 워치페이스.
**Watch Face Format(WFF) v2** — 코드 없는 리소스 전용 APK 라서 **갤럭시 워치5(Wear OS 5 / One UI Watch)의
시계 화면 목록에 정상으로 뜬다.**

![미리보기](docs/preview.png)

```
┌──────── 원형 무대 ────────┐
     12.10 (목)    ← 35px 크레파스 날짜·요일 ([DAY_OF_WEEK] 1~7 + Condition)
        8:32 PM    ← 110px 큰 시간 — 기본 12시간제(앞자리 0 생략) + 오른쪽 위 AM/PM
                      자리마다 파스텔 색, 살랑살랑 흔들린다 (24시간제면 `08:32`)
      ☀ 8°  🔋85%  ← 픽셀 아이콘 + 날씨([WEATHER.TEMPERATURE]) · 배터리 잔량
       🐾 4,520    ← 픽셀 발도장 + 오늘 걸음수([STEP_COUNT])
   16초마다 96종 중 16마리 — 84px 캐릭터가 126~183px 를 자유롭게 오간다
   (시계 숫자 코앞까지 쑥 들어왔다가 바깥까지 나간다)
└──────────────────────────┘
```

> **2.2 모던 픽셀·파스텔 리디자인.** 2.1 의 움직임(로밍·산책·홉·방향 반전)은 그대로 두고 그림과 비율을 다듬었다.
> 포켓몬은 82px → 64px → **74px → 84px** 로 맞췄고, 그만큼 가운데 시간이 **110px** 로 커졌다.
> 숫자는 요즘 감성의 둥근 크레파스 손글씨로 다시 그렸고, 색은 형광기 없는 파스텔
> (소프트 코랄·파스텔 스카이·버터 옐로·세이지 민트·소프트 라벤더)로 바꿨다.
> 하단 정보에는 작은 픽셀 아이콘(해·배터리·발도장)이 붙는다.
>
> **2.2+ 자유 왕복 (PR #5 후속).** 포켓몬이 걷는 띠를 162~178px 에서 **128~178px** 로 크게 넓혔다.
> 마리마다 반지름 파동 진폭이 14~22.5px 라, 어떤 아이는 시계 숫자 코앞까지 쑥 들어왔다가 원 가장자리
> 가까이까지 나간다. 로밍은 무리마다 **두 마리**가 서로 반대 방향으로 돌고 각도도 천천히 흔들려
> 같은 자리를 똑같이 다시 지나지 않는다. 포켓몬이 숫자 앞을 지나도 글자가 가려지지 않도록
> `pokemon_stage` 는 `text_layer`·`time_layer` 보다 먼저(뒤에) 그려진다.
>
> **2.2.2 — 12시간제 AM/PM (versionCode 10).** 기본이 **12시간제**다. 1~9시에는 시 십의 자리를
> 감춰(`alpha 0`) 앞자리 0 없이 `8:32` 로 그리고, 숨긴 폭을 0 으로 쳐서 **세 글자 + 콜론만으로
> 가운데 정렬**한다(10~12시는 `12:35` 네 글자). 시간 오른쪽 위에는 작은 **AM / PM**(38px 크레파스
> 알파벳 · 진초록 테두리)이 붙는다. 꾸미기에서 **24시간제**를 켜면 `08:32` 두 자리로 돌아가고
> AM/PM 은 숨는다. 포켓몬은 한 번 더 커져 **84px**(궤도 128~170px, 가장자리 여유 13px).
>
> **2.3.0 — 포켓몬 96종 · 16마리 동시 (versionCode 12).** 까바 요청 "포켓몬 종류를 늘려주고
> 나오는 숫자도 늘려줘". 1·2세대에서 42종을 더해 **96종**으로 늘리고, 무리를 다섯(10~11마리)에서
> **여섯(16마리씩)** 으로 바꿨다. 16초마다 다음 무리로 바뀌어 96초에 96종이 한 바퀴 돈다.
> 한 궤도에 16마리가 서므로 반지름 밴드를 **126~183px** 로 더 넓히고(진폭 16~22px), 자리(kerning)는
> 스프라이트 네모가 아니라 **보이는 몸통 폭**으로 나눠 잉크가 겹치는 곳을 줄였다. 가장자리는 상자(84px)
> 모서리가 아니라 **잉크**로 재어 2px 안쪽에 머문다(`tools/wff_check.py`). 또 숫자 **6** 의 아래 동그라미가
> 중간에 끊겨 보이던 것을 닫아(글리프 v0~v3 재생성) `6:46` 처럼 6이 두 번 나와도 또렷하다.
>
> **2.2.3 — 시간 숫자가 위아래로 크게 (versionCode 11).** 까바 요청 "글씨 더 크게 움직이게 해줘
> 위아래로"(숫자). 네 자리와 콜론이 자리마다 따로 **위아래로 22~25px** 오르내린다(진폭 11~12.6px,
> 예전 1.6~2.4px 의 다섯 배). 좌우·기울기는 그대로 조용하고, 숫자가 내려와도 날씨·걸음수 줄과
> 겹치지 않도록 하단 두 줄을 6px 내렸다. AOD 는 예전처럼 흔들림 없이 멈춰 번인을 막는다.
> 구조·좌표·확장 방법은 **[docs/WFF-SKELETON.md](docs/WFF-SKELETON.md)** 에 정리했다.

## 왜 WFF 로 바꿨나

Wear OS 5·6(One UI Watch)은 예전 `WallpaperService`(=`WatchFaceService`) 방식 워치페이스를
**시계 화면 목록에서 숨긴다.** 앱 목록에는 보이지만 시계 화면 고르는 곳에는 뜨지 않는다.
WFF 는 구글·삼성이 정한 XML 규격으로, APK 안에 `res/raw/watchface.xml` 하나와 그림 리소스만 들어가고
`android:hasCode="false"` 여야 한다. 그래서 v1.3 의 Kotlin 렌더러·WallpaperService·안내 Activity 는
APK 에서 빠지고 `legacy/v1-engine/` 에 참고용으로만 남아 있다.

## 지금 들어 있는 것 (2.3.0, versionCode 12)

| 항목 | 내용 |
|---|---|
| 포맷 | `com.google.wear.watchface.format.version = 2` · `minSdk 33` · `targetSdk 34` |
| 다이얼 | OLED 다크(#04060B) + 가운데 딥 네이비 방사형 그라데이션만 (바깥 베젤 링·60칸 눈금 없음) |
| 시계 | 크레파스 큰 숫자 (기본 **12시간제** `8:32` · 24시간제 `08:32`, **110px**) — **시·분 네 자리와 콜론을 따로 그려 자리마다 색**을 준다(색은 바깥 `PartText`/`PartImage` 의 `tintColor`). 알록달록(파스텔: 소프트 코랄·파스텔 스카이·버터 옐로·세이지 민트·소프트 라벤더) / 화이트(단색) 선택 |
| 12시간제 | 기본값. `[HOUR_1_12]`(1~12)로 그리고 1~9시에는 시 십의 자리를 숨겨(`alpha 0` · 폭 0) `8:32` 세 글자만 가운데 정렬. 오른쪽 위에 **AM / PM**(`[AMPM_STRING]`, 38px, 진초록 테두리) — `hourFormat` 은 AOD 에서 12/24 로 갈린다 |
| 24시간제 | 꾸미기 토글 `BooleanConfiguration hour24`(기본 꺼짐) — 켜면 `[HOUR_0_23]` 두 자리 `08:32`, AM/PM 은 `alpha 0` |
| 시간 애니메이션 | 자리마다 `x`·`y`·`angle` 로 흔든다(그림책처럼). **y 는 진폭 11~12.6px — 한 자리가 위아래로 22~25px 오르내린다**(2.2.3), x·기울기는 미세하게. **AOD 에서는 완전히 멈춘다** |
| 날짜 | `12.10 (목)` (**35px** — 시간보다 확실히 작다) — `[MONTH].[DAY]` + `[DAY_OF_WEEK]`(1=일~7=토) 일곱 갈래 `Condition` |
| 상태줄 | 픽셀 해 아이콘 + `8°`, 픽셀 배터리 아이콘 + `85%` — `[WEATHER.TEMPERATURE]`+`[BATTERY_PERCENT]`, 날씨가 없으면 배터리만(`Condition`) |
| 걸음수 | 픽셀 발도장 아이콘 + `[STEP_COUNT]` (`numberFormat("#,###")` → `4,520`) |
| 포켓몬 | **96종 전부** — 16마리씩 여섯 무리가 16초마다 교대(96초에 한 바퀴). 2프레임 `SequenceImages` 4fps |
| 움직임 | 무리마다 ①**로밍 2마리**(18·24·30°/s · 서로 반대 방향 + 각도 흔들림 ±4~10°)가 무대 둘레를 돌고, ②**산책**은 제 호(弧)를 삼각파로 왕복(진폭 ±2~13°, 주기 5~30초, 걸음 속도 1.5~10°/s), ③**꼼지락**은 제자리에서 들썩. 모두 반지름 파동 **126~183px**(진폭 16~22px) + 홉 + 살랑 기울기 |
| 방향 | `scaleX` 는 **실제 진행 방향(dx/dt 부호)** 에서 뽑는다 — 원본 그림이 왼쪽을 보므로 오른쪽 진행이 −1 |
| 겹침 | 잉크 폭만큼 자리를 나눠 갖는 배치(kerning) + 이웃과의 여유 안에서만 흔들기 → 산책끼리는 거의 겹치지 않는다. 겹침은 로밍 두 마리가 무리를 지나갈 때뿐(뒤 레이어) |
| 연속성 | 주파수는 6°/s 의 배수, 삼각파 주기는 60의 약수, 시간식은 `[MINUTE]*60 + [SECOND_MILLISECOND]` → 분·시 경계에서 튀지 않는다 (`tools/wff_check.py` 가 검사) |
| 리소스 | 1·2세대 96종 × 2프레임 = 192장(**84px**), 크레파스 글리프 92장(숫자 4변형·요일 3변형·알파벳 A·M·P 2변형 포함) + 픽셀 아이콘 6장 |
| 잔디 배경 | 꾸미기에서 켜고 끄는 450×450 도트 **포켓몬 슬립 스타일 연두 풀밭**(`bg_grass_v0`, `BooleanConfiguration grassBg`, 기본 꺼짐) — 위 `#7cd962`→아래 `#4cb845` 그라데이션 + 풀포기·데이지·잔디 결. 다이얼 위·포켓몬 아래. **AOD 에서는 언제나 숨김** |
| 글자 테두리 | 시간·날짜·하단 정보마다 같은 글자를 진초록(`#99103312`)으로 네 방향에 깔아 테두리로 쓴다 — 밝은 잔디 위에서도 또렷하게 (다크 다이얼에서는 거의 안 보임) |
| AOD | 포켓몬·글자·흔들리는 시간을 모두 숨기고 저휘도 단색 시간만 (번인·배터리). 12시간제면 `8:32`, 24시간제면 `08:32` — `hourFormat` 이 리터럴 enum 이라 `Condition` 으로 두 벌을 가른다 |

## 저장소 구조

```
app/src/main/
  AndroidManifest.xml      # hasCode=false + WFF format.version=2 (service/activity 없음)
  res/raw/watchface.xml    # ★ 워치페이스 정의 (레이아웃·데이터식·애니메이션)
  res/xml/watch_face_info.xml  # 시계 화면 목록 미리보기 포인터
  res/drawable-nodpi/      # spr_<종>_<프레임>.png · glyph_*.png · bg_grass_v0.png (WFF 가 읽는 유일한 그림 위치)
  res/drawable/            # preview.png(목록 미리보기) · ic_launcher.png
app/debug.keystore         # 고정 debug 서명 키(공개 테스트용) — 로컬·CI 가 같은 서명으로 빌드
  src/test/java/…/WffSkeletonTest.java  # WFF 패키지 검사(단위 테스트)
legacy/v1-engine/          # v1.3 Kotlin 엔진·WallpaperService·안내 Activity (빌드 제외, 참고용)
preview/                   # JVM(Java2D) 미리보기 — legacy 엔진 그대로 v1.3 화면을 다시 그려 본다
tools/
  assets-src/              # 원본 그림(스프라이트·글리프 PNG + glyphs.json) — 이제 앱에 안 들어간다
  wff_pack.py              # assets-src → res/drawable-nodpi (글리프를 97px 상자로 정규화)
  wff_gen.py               # ★ 포켓몬 96마리 무대 · 시간 숫자 5칸 · 오전/오후를 watchface.xml 에 채운다
  wff_check.py             # ★ watchface.xml 의 식을 실제로 계산해 반지름·연속성·scaleX·겹침을 검사
  wff_preview.py           # watchface.xml 과 같은 계산으로 미리보기 PNG 생성
  gen_assets.py, sprites.py, glyphs.py, glyph_check.py   # 그림 생성기
docs/WFF-SKELETON.md       # ★ 까바 쪽 확장 안내
```

## 빌드 · 테스트 · 검증

```bash
./gradlew testDebugUnitTest     # WFF 패키지 검사(리소스 참조·이름 규칙·글리프 상자·manifest)
./gradlew assembleDebug         # app/build/outputs/apk/debug/app-debug.apk
python3 tools/wff_pack.py       # 그림 원본을 res/drawable-nodpi 로 다시 패킹
python3 tools/wff_gen.py        # watchface.xml 의 GENERATED 구역(무대·시간 숫자) 다시 채우기
python3 tools/wff_preview.py    # res/drawable/preview.png · docs/preview.png · preview-out/ 다시 그리기
python3 tools/gen_assets.py background   # 잔디 배경 원본(tools/assets-src/bg_grass.png) 다시 굽기
python3 tools/gen_assets.py letters      # 오전/오후 알파벳 A·M·P 글리프(tools/assets-src/glyphs/A_v0.png …) 다시 굽기
python3 tools/wff_check.py      # 무대 식 검사 (반지름 126~183 · 잉크 가장자리 · 60초 연속성 · scaleX)
```

APK 가 WFF 규격인지 확인:

```bash
# 1) 공식 XML 검증기 (google/watchface 의 wff-validator)
java -jar wff-validator.jar 2 app/src/main/res/raw/watchface.xml
#    → ✅ PASSED : … is valid against watch face format version #2

# 2) APK 안의 매니페스트·코드 유무
aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk | head
#    property: name='com.google.wear.watchface.format.version' value='2'
unzip -l app/build/outputs/apk/debug/app-debug.apk | grep -c classes.dex   # 0 이어야 한다

# 3) 서명 (기존 v1.3 과 같은 debug 키 → 덮어 설치 가능)
apksigner verify --print-certs app/build/outputs/apk/debug/app-debug.apk
#    SHA-256 dc447b94…795b  (app/debug.keystore, CN=Android Debug)
```

- `compileSdk 34`, `minSdk 33`, `targetSdk 34`
- debug 빌드는 R8 축소를 켠다 — R 클래스까지 지워져 `classes.dex` 가 아예 만들어지지 않는다.
  (WFF 번들에는 어떤 코드도 들어가면 안 된다.)
- CI(`.github/workflows/build.yml`)는 `testDebugUnitTest` → `assembleDebug` → 아티팩트 업로드.

## 설치 (2.2.1 부터는 같은 서명으로 덮어 설치)

2.2.1 부터는 저장소에 함께 둔 **고정 debug 키**(`app/debug.keystore`)로 서명한다.
예전에는 CI 러너가 매번 새 `~/.android/debug.keystore` 를 만들어 서명해서, 새 APK 가
예전 것을 덮어쓰지 못했다(`INSTALL_FAILED_UPDATE_INCOMPATIBLE`). 이제 로컬·CI 가 같은 키로 빌드한다.
랜덤 키로 서명된 예전 APK 가 이미 설치돼 있다면 **한 번만 지우고** 설치한다.

```bash
adb uninstall com.kkabi.pokewatchface  # (예전 키로 설치돼 있을 때 한 번)
adb install -r app-debug.apk          # 워치에 연결된 adb
```
폰만 있으면 **Wear Installer 2**(또는 Bugjaeger)로 워치에 무선 디버깅 연결 후 APK 를 전송한다.
설치 후 시계 화면을 길게 눌러 목록에서 **포켓몬 러닝**을 고른다. 첫 설치라면 워치를 한 번 껐다 켜면 목록에 올라온다.

## 크레파스 글리프

- 숫자 0–9 각 4가지 변형, 요일 한글 월화수목금토일 각 3가지 변형 — `tools/assets-src/glyphs/`
- 기호: 콜론·마침표·쉼표·괄호·발자국·퍼센트(%)·도(°)·영하(−)
- WFF `<BitmapFont>` 는 글자 하나에 그림 하나라서, 지금 폰트(`crayon`)는 **v0 변형만** 쓴다.
  자리마다 다른 손글씨를 쓰려면 `font_alt` 같은 BitmapFont 를 하나 더 만들어 v1/v2/v3 글리프를 연결한다.
- `tools/wff_pack.py` 가 글리프를 **97px 높이 · baseline 84px** 상자로 맞춰 넣는다.
  글리프마다 em(84·80·52·46…)이 달라 그대로 쓰면 `°`·`.` 이 엉뚱한 높이에 붙기 때문이다.
- 같은 숫자가 한 줄에 두 번 나와도 다르게 보이게 하는 처리는 v1.3 렌더러 쪽 이야기다.
  WFF 에서는 변형 폰트를 골라 쓰는 방식으로 바꿔야 한다.

## 포켓몬 스프라이트

![스프라이트 96종 × 2프레임](docs/sprites.png)

| 항목 | 값 |
|---|---|
| 원본 | [msikma/pokesprite](https://github.com/msikma/pokesprite) `pokemon-gen8/regular/*.png` (68×56, 투명 PNG) |
| 캔버스 | 48×48 (`Layout.SPRITE_SIZE`), 발바닥 줄 = 46 (`Layout.SPRITE_GROUND`) |
| WFF 배치 | `<PartAnimatedImage width="84" height="84">` + `SequenceImages frameRate="4"` (48도트를 최근접 확대해 1:1 로 그린다) |
| 범위 | 1세대 54 · 2세대 42 = **96종**(프리져·칠색조만 48×45 본문 한계를 넘어 뺐다). 3세대 이후는 넣지 않는다 |

| 1세대 (54) | 2세대 (42) |
|---|---|
| 피카츄 · 파이리 · 꼬부기 · 이상해씨 · 이브이 · 푸린 · 고라파덕 · 팬텀 · 잠만보 · 구구 · 리자몽 · 잉어킹 · 뮤츠 · 냐옹 · 식스테일 · 윈디 · 야돈 · 라프라스 · 망나뇽 · 메타몽 · 샤미드 · 쥬피썬더 · 부스터 · 거북왕 · 이상해꽃 · 갸라도스 · 뮤 · 고오스 · 또가스 · 파오리 · 라이츄 · 삐삐 · 나인테일 · 가디 · 주뱃 · 후딘 · 괴력몬 · 고우스트 · 롱스톤 · 시라소몬 · 럭키 · 캥카 · 스라크 · 에레브 · 마그마 · 켄타로스 · 프테라 · 썬더 · 파이어 · 미뇽 · 신뇽 · 폴리곤 · 아쿠스타 · 마임맨 | 치코리타 · 브케인 · 리아코 · 토게피 · 마릴 · 메리프 · 꼬리선 · 피츄 · 헤라크로스 · 무장조 · 루기아 · 블레이범 · 메가니움 · 장크로다일 · 에브이 · 블래키 · 우파 · 누오 · 전룡 · 핫삼 · 코리갑 · 세레비 · 폴리곤2 · 마기라스 · 크로뱃 · 토게틱 · 아르코 · 니로우 · 야도킹 · 무우마 · 마자용 · 글라이거 · 깜지곰 · 링곰 · 헬가 · 킹드라 · 밀탱크 · 해피너스 · 꼬지모 · 라이코 · 앤테이 · 스이쿤 |

```bash
python3 tools/gen_assets.py sprites   # 원본 내려받기 + 스프라이트 생성
python3 tools/gen_assets.py contact   # 96종 × 2프레임 검수 시트(docs/sprites.png)
python3 tools/gen_assets.py weekday   # 요일 한글 글리프만 다시 생성
python3 tools/gen_assets.py digit3    # 숫자 하나만 다시 생성(예: 3) — 나머지 숫자는 그대로 둔다
python3 tools/gen_assets.py digit6    # 6 하나만 다시 생성(2.3.0 에서 배를 닫았다)
python3 tools/wff_pack.py             # ★ res/drawable-nodpi 로 패킹 (이후 필수)
```

## v1.3 과 달라진 점 (WFF 제약)

| v1.3 (WallpaperService) | v2.0 ~ 2.2+ WFF |
|---|---|
| 12~15마리 실시간 물리(충돌·반발·홉) | WFF 에 물리 루프가 없다 → 미리 계산한 궤도·위상 + 시간 식(궤도 이동·좌우 반전·홉)으로 대체 |
| 매 프레임 캔버스 렌더 | 1초/프레임 단위 식 평가, 선언형 레이아웃 |
| 꾸미기에서 시간 색 선택 | `<ColorConfiguration id="timeColor">` + `<Editable value="true"/>` 로 구현 (알록달록/화이트) |
| 앱 안내 화면(MainActivity) | 없음 — 설치하면 시계 화면 목록에 바로 뜬다 |
| assets/ 에서 PNG 로드 | `res/drawable-nodpi/` 리소스만 읽는다 |

## 저작권

팬 프로젝트다. 포켓몬 이름·캐릭터와 스프라이트의 권리는 Nintendo · Creatures · GAME FREAK 에 있고,
스프라이트는 [msikma/pokesprite](https://github.com/msikma/pokesprite)(MIT) 배포본을 쓴다.
상업적 이용·재배포는 하지 않는다. 코드는 자유롭게 참고해도 된다.
