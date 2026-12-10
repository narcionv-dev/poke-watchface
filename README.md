# ⌚ 포켓몬 러닝 — 갤럭시워치5 워치페이스 (WFF)

[![Build](https://github.com/narcionv-dev/poke-watchface/actions/workflows/build.yml/badge.svg)](https://github.com/narcionv-dev/poke-watchface/actions/workflows/build.yml)

크레파스 손글씨 시계와 1·2세대 포켓몬이 뛰어다니는 Wear OS 워치페이스.
**Watch Face Format(WFF) v2** — 코드 없는 리소스 전용 APK 라서 **갤럭시 워치5(Wear OS 5 / One UI Watch)의
시계 화면 목록에 정상으로 뜬다.**

![미리보기](docs/preview.png)

```
┌──────── 원형 무대 ────────┐
     12.10 (목)   ← 크레파스 손글씨 날짜·요일
       12:35      ← 크레파스 손글씨 큰 시간 (24시간)
      ☀ 8°  85%   ← 날씨([WEATHER.TEMPERATURE]) · 배터리 잔량
      👣 4,520    ← 크레파스 발자국 + 오늘 걸음수([STEP_COUNT])
   포켓몬 2프레임 도트가 무대 둘레를 달린다 (지금은 예시 4마리)
└──────────────────────────┘
```

> **이 커밋은 1단계 골격이다.** 예전 `WatchFaceService` 방식(v1.3)을 WFF 로 옮기는 첫 단계로,
> 시계·날짜·상태줄·걸음수·다이얼·포켓몬 4마리 예시까지 들어 있다.
> 12~15마리 무리 이동·시간대 교체·색상 스타일·조판 다듬기는 까바(`@narcion-spec`) 쪽 PR 로 이어진다.
> 구조와 확장 방법은 **[docs/WFF-SKELETON.md](docs/WFF-SKELETON.md)** 에 정리했다.

## 왜 WFF 로 바꿨나

Wear OS 5·6(One UI Watch)은 예전 `WallpaperService`(=`WatchFaceService`) 방식 워치페이스를
**시계 화면 목록에서 숨긴다.** 앱 목록에는 보이지만 시계 화면 고르는 곳에는 뜨지 않는다.
WFF 는 구글·삼성이 정한 XML 규격으로, APK 안에 `res/raw/watchface.xml` 하나와 그림 리소스만 들어가고
`android:hasCode="false"` 여야 한다. 그래서 v1.3 의 Kotlin 렌더러·WallpaperService·안내 Activity 는
APK 에서 빠지고 `legacy/v1-engine/` 에 참고용으로만 남아 있다.

## 지금 들어 있는 것 (v2.0-wff-base, versionCode 5)

| 항목 | 내용 |
|---|---|
| 포맷 | `com.google.wear.watchface.format.version = 2` · `minSdk 33` · `targetSdk 34` |
| 다이얼 | OLED 다크(#04060B) + 가운데 딥 네이비 방사형 그라데이션, 금·은 스윕 그라데이션 베젤 링 2줄, 60칸 눈금 |
| 시계 | 크레파스 `<BitmapFont>` 큰 숫자 `hh:mm` (24시간). AOD 는 같은 자리에 낮은 휘도 |
| 날짜 | `12.10 (목)` — `[MONTH].[DAY] ([DAY_OF_WEEK_S])` |
| 상태줄 | `8°  85%` — `[WEATHER.TEMPERATURE]`+`[BATTERY_PERCENT]`, 날씨가 없으면 배터리만(`Condition`) |
| 걸음수 | 발자국 아이콘 + `[STEP_COUNT]` (`numberFormat("#,###")` → `4,520`) |
| 포켓몬 | 2프레임 `SequenceImages` 4마리(피카츄·이상해씨·파이리·이브이)가 `[SECOND_MILLISECOND]` 식으로 원 궤도 이동. **예시** |
| 리소스 | 1·2세대 54종 × 2프레임 = 108장, 크레파스 글리프 80장(숫자 4변형·요일 3변형 포함) |
| AOD | 글자·포켓몬·눈금은 숨기고 시간만 저휘도 (번인 방지) |

## 저장소 구조

```
app/src/main/
  AndroidManifest.xml      # hasCode=false + WFF format.version=2 (service/activity 없음)
  res/raw/watchface.xml    # ★ 워치페이스 정의 (레이아웃·데이터식·애니메이션)
  res/xml/watch_face_info.xml  # 시계 화면 목록 미리보기 포인터
  res/drawable-nodpi/      # spr_<종>_<프레임>.png · glyph_*.png (WFF 가 읽는 유일한 그림 위치)
  res/drawable/            # preview.png(목록 미리보기) · ic_launcher.png
  src/test/java/…/WffSkeletonTest.java  # WFF 패키지 검사(단위 테스트)
legacy/v1-engine/          # v1.3 Kotlin 엔진·WallpaperService·안내 Activity (빌드 제외, 참고용)
preview/                   # JVM(Java2D) 미리보기 — legacy 엔진 그대로 v1.3 화면을 다시 그려 본다
tools/
  assets-src/              # 원본 그림(스프라이트·글리프 PNG + glyphs.json) — 이제 앱에 안 들어간다
  wff_pack.py              # assets-src → res/drawable-nodpi (글리프를 97px 상자로 정규화)
  wff_preview.py           # watchface.xml 과 같은 좌표로 미리보기 PNG 생성
  gen_assets.py, sprites.py, glyphs.py, glyph_check.py   # 그림 생성기
docs/WFF-SKELETON.md       # ★ 까바 쪽 확장 안내
```

## 빌드 · 테스트 · 검증

```bash
./gradlew testDebugUnitTest     # WFF 패키지 검사(리소스 참조·이름 규칙·글리프 상자·manifest)
./gradlew assembleDebug         # app/build/outputs/apk/debug/app-debug.apk
python3 tools/wff_pack.py       # 그림 원본을 res/drawable-nodpi 로 다시 패킹
python3 tools/wff_preview.py    # res/drawable/preview.png · docs/preview.png 다시 그리기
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
#    SHA-256 8e5232fe…628e8
```

- `compileSdk 34`, `minSdk 33`, `targetSdk 34`
- debug 빌드는 R8 축소를 켠다 — R 클래스까지 지워져 `classes.dex` 가 아예 만들어지지 않는다.
  (WFF 번들에는 어떤 코드도 들어가면 안 된다.)
- CI(`.github/workflows/build.yml`)는 `testDebugUnitTest` → `assembleDebug` → 아티팩트 업로드.

## 설치 (같은 서명이라 v1.3 위에 덮어 설치)

```bash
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

![스프라이트 54종 × 2프레임](docs/sprites.png)

| 항목 | 값 |
|---|---|
| 원본 | [msikma/pokesprite](https://github.com/msikma/pokesprite) `pokemon-gen8/regular/*.png` (68×56, 투명 PNG) |
| 캔버스 | 48×48 (`Layout.SPRITE_SIZE`), 발바닥 줄 = 46 (`Layout.SPRITE_GROUND`) |
| WFF 배치 | `<PartAnimatedImage width="82" height="82">` + `SequenceImages frameRate="4"` |
| 범위 | 1세대 30 · 2세대 24 = **54종**. 3세대 이후는 넣지 않는다 |

| 1세대 (30) | 2세대 (24) |
|---|---|
| 피카츄 · 파이리 · 꼬부기 · 이상해씨 · 이브이 · 푸린 · 고라파덕 · 팬텀 · 잠만보 · 구구 · 리자몽 · 잉어킹 · 뮤츠 · 냐옹 · 식스테일 · 윈디 · 야돈 · 라프라스 · 망나뇽 · 메타몽 · 샤미드 · 쥬피썬더 · 부스터 · 거북왕 · 이상해꽃 · 갸라도스 · 뮤 · 고오스 · 또가스 · 파오리 | 치코리타 · 브케인 · 리아코 · 토게피 · 마릴 · 메리프 · 꼬리선 · 피츄 · 헤라크로스 · 무장조 · 루기아 · 블레이범 · 메가니움 · 장크로다일 · 에브이 · 블래키 · 우파 · 누오 · 전룡 · 핫삼 · 코리갑 · 세레비 · 폴리곤2 · 마기라스 |

```bash
python3 tools/gen_assets.py sprites   # 원본 내려받기 + 스프라이트 생성
python3 tools/gen_assets.py contact   # 54종 × 2프레임 검수 시트(docs/sprites.png)
python3 tools/gen_assets.py weekday   # 요일 한글 글리프만 다시 생성
python3 tools/wff_pack.py             # ★ res/drawable-nodpi 로 패킹 (이후 필수)
```

## v1.3 과 달라진 점 (WFF 제약)

| v1.3 (WallpaperService) | v2.0 WFF |
|---|---|
| 12~15마리 실시간 물리(충돌·반발·홉) | WFF 에 물리 루프가 없다 → 시간 식 기반 궤도·애니메이션으로 대체 (지금 예시 4마리) |
| 매 프레임 캔버스 렌더 | 1초/프레임 단위 식 평가, 선언형 레이아웃 |
| 꾸미기에서 시간 색·날씨 슬롯 선택 | `UserConfiguration`·`ComplicationSlot` 으로 다시 구현해야 함 (미포함) |
| 앱 안내 화면(MainActivity) | 없음 — 설치하면 시계 화면 목록에 바로 뜬다 |
| assets/ 에서 PNG 로드 | `res/drawable-nodpi/` 리소스만 읽는다 |

## 저작권

팬 프로젝트다. 포켓몬 이름·캐릭터와 스프라이트의 권리는 Nintendo · Creatures · GAME FREAK 에 있고,
스프라이트는 [msikma/pokesprite](https://github.com/msikma/pokesprite)(MIT) 배포본을 쓴다.
상업적 이용·재배포는 하지 않는다. 코드는 자유롭게 참고해도 된다.
