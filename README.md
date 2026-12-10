# ⌚ 포켓몬 러닝 — 갤럭시워치5 워치페이스

[![Build](https://github.com/narcionv-dev/poke-watchface/actions/workflows/build.yml/badge.svg)](https://github.com/narcionv-dev/poke-watchface/actions/workflows/build.yml)

크레파스 손글씨 시계와 1·2세대 포켓몬이 뛰어다니는 Wear OS 커스텀 워치페이스.
갤럭시워치5(Wear OS 3.5–5, 450×450 / 396×396 원형) 기준으로 만들었다.

![미리보기](docs/preview.png)

```
┌──────── 원형 무대 ────────┐
     12.10 (목)   ← 크레파스 손글씨 날짜·요일
       12:35      ← 크레파스 손글씨 큰 시간
      👣 4,520    ← 크레파스 발자국 + 오늘 걸음수(컴플리케이션)
   포켓몬 9–12마리가 저마다 구역을 맡아 둘레를 달림
└──────────────────────────┘
```

## 산출물

| 파일 | 설명 |
|---|---|
| `app/build/outputs/apk/debug/app-debug.apk` | 사이드로딩용 APK (debug 서명) |
| GitHub Actions `app-debug-apk` 아티팩트 | `main` 푸시·PR마다 자동 빌드된 같은 APK |
| `preview-out/poke-watchface-preview.png` | 인터랙티브 + AOD 합성 미리보기 |
| `preview-out/face-interactive.png` / `face-ambient.png` | 각 모드 450×450 |
| `preview-out/face-396.png` | 396×396(갤럭시워치4·5 40mm) 확인용 |

## 빌드·테스트·미리보기

```bash
./gradlew testDebugUnitTest     # 엔진 단위 테스트 (경계·혼합·교체·글자 변형)
./gradlew assembleDebug         # APK 생성
./gradlew :preview:run --args="$PWD"   # 실제 엔진으로 미리보기 PNG 생성
```

- `compileSdk 34`, `targetSdk 33`, `minSdk 30`
- `androidx.wear.watchface:watchface:1.2.1` 의 `Renderer.CanvasRenderer2` 사용
- 인터랙티브 33ms(≈30fps) 갱신, AOD에서는 포켓몬·배경을 그리지 않고 시간만 저휘도로 표시

### CI (`.github/workflows/build.yml`)

`main` 푸시 · PR · 수동 실행(`workflow_dispatch`)마다

1. JDK 17 + Android SDK(platform 34, build-tools 34.0.0)
2. `./gradlew testDebugUnitTest`
3. `./gradlew assembleDebug`
4. 아티팩트 `app-debug-apk` (`app/build/outputs/apk/debug/app-debug.apk`)와 테스트 리포트 업로드

## 설치

```bash
adb install -r app-debug.apk   # 워치에 연결된 adb
```
설치 후 시계 화면을 길게 눌러 워치페이스 목록에서 **포켓몬 러닝**을 고른다.

## 구조

```
app/src/main/java/com/kkabi/pokewatchface/
  core/            # 순수 코틀린 엔진 (안드로이드 의존 없음 → 테스트·미리보기 공용)
    Species.kt     # 1·2세대 24종 목록
    Stage.kt       # 원형 무대 · 중앙 안전 타원 · 반사
    Runner.kt      # 한 마리의 이동/바운스/기울기/2프레임
    Herd.kt        # 9–12마리, 구역(각도) 나눠 맡기, 18–25초마다 일부 교체
    TextComposer.kt# 시간·날짜·걸음수 → 크레파스 글리프
    LineLayout.kt  # 글리프 줄 배치(중앙 정렬·베이스라인)
    Layout.kt      # 450 기준 화면 배치
    Scene.kt       # 상태 묶음 + 글자 숨쉬기/통통 튀기
  PokeRenderer.kt        # 캔버스 그리기(배경·포켓몬·글자·AOD)
  PokeWatchFaceService.kt# WallpaperService + 걸음수 컴플리케이션 슬롯
  MainActivity.kt        # 설치 안내 화면
app/src/main/assets/
  sprites/         # 24종 × 2프레임 (48×48 도트 캔버스)
  glyphs/          # 크레파스 글리프 PNG 73장
  glyphs.json      # 글리프 크기·베이스라인·em
tools/             # 스프라이트·글리프 생성기 (Python/Pillow)
preview/           # JVM(Java2D) 미리보기 렌더러 — 앱과 같은 엔진 사용
```

## 포켓몬 스프라이트

![스프라이트 24종 × 2프레임](docs/sprites.png)

정통 픽셀 아이콘을 **원본 픽셀 그대로** 쓴다. 리사이즈·보간 없이 크롭과 정수 위치
배치만 하므로 도트가 뭉개지지 않는다.

| 항목 | 값 |
|---|---|
| 원본 | [msikma/pokesprite](https://github.com/msikma/pokesprite) `pokemon-gen8/regular/*.png` (68×56, 투명 PNG) |
| 캔버스 | 48×48 (`Layout.SPRITE_SIZE`), 발바닥 줄 = 46 (`Layout.SPRITE_GROUND`) |
| 가로 | 콘텐츠를 가로 중앙 정렬 |
| 2프레임 | 0프레임 = 지면, 1프레임 = 1도트 위로 든 스텝 (픽셀 재계산 없음) |
| 앱 렌더링 | `Paint()` (필터 끔) + `Layout.spriteScale` — 450 화면에서 1도트 = 2px |

- 원본은 `tools/sprite-src/`에 캐시되고, 출처 URL·SHA-256이 `tools/sprite-src/sources.json`에 남는다.
- `python3 tools/gen_assets.py sprites` — 내려받기 + `assets/sprites/*.png` 생성
- `python3 tools/gen_assets.py contact` — 24종 × 2프레임 5배 확대 검수 시트
- `python3 tools/gen_assets.py weekday` — 요일 한글 7자 + 발자국만 다시 생성 (숫자·기호는 그대로)
- `python3 tools/glyph_check.py` — 시계와 같은 크기로 날짜·걸음수 줄을 조판해 4배 확대 검수

| 1세대 (13) | 2세대 (11) |
|---|---|
| 피카츄 · 파이리 · 꼬부기 · 이상해씨 · 이브이 · 푸린 · 고라파덕 · 팬텀 · 잠만보 · 구구 · 리자몽 · 잉어킹 · 뮤츠 | 치코리타 · 브케인 · 리아코 · 토게피 · 마릴 · 메리프 · 꼬리선 · 피츄 · 헤라크로스 · 무장조 · 루기아 |

- 3세대 이후는 쓰지 않는다 (`SpeciesCatalogTest`가 검증)
- 한 번에 9–12마리(396→10, 450→11, 466 이상→12), 1·2세대를 5+5 / 6+5로 섞는다
- **구역 배치**: 원형 무대 둘레를 마릿수만큼 똑같이 나눠(450에서 32.7°) 한 마리가 한 구역을 맡고,
  자기 구역 안에서만 목표를 골라 뛴다 → 한쪽에 몰리거나 반대쪽이 비는 일이 없다
- **겹침 방지**: 가까워지면 서로 밀어내고(척력), 목표도 이웃과 먼 쪽을 고른다 (테스트로 최소 간격 검증)
- **키 높이 반영**: 머리가 큰 포켓몬은 위·아래 좁은 구역을 피해 좌우 구역으로 돌려 세우고,
  한 무리에 3마리까지만 쓴다 (화면 밖으로 머리가 잘리거나 글자를 덮지 않게)
- 18–25초마다 절반이 점프해 사라지고 새 포켓몬이 0.3–0.5초 간격으로 하나씩 들어온다.
  나간 아이의 구역은 새로 온 아이가 그대로 이어받는다
- 발밑 그림자, 위아래 바운스, 진행 방향 좌우 반전, 살짝 기울기, 2프레임 달리기
- 중앙 안전 타원(시간·날짜·걸음수)과 원형 경계를 넘지 않는다 (테스트로 60초×30fps 검증)
- 벽에 닿으면 살짝만 튕기고 미끄러져 부드럽게 돈다

## 다이얼 (OLED 다크 · 메탈 베젤)

- 바탕은 OLED에 가까운 거의 검정(#04060B)에, 가운데만 아주 옅은 딥 네이비로 번지는 빛
- 크레파스 그림과 어울리도록 과하지 않게: **금·은이 번갈아 도는 가는 베젤 링** 두 줄과
  60칸 인덱스 눈금(12·3·6·9시만 조금 길고 밝다)
- 글자 뒤에는 아주 얇은 어두운 테를 깔아, 포켓몬이 글자 뒤로 지나가도 또렷하게 읽힌다
- AOD는 검은 화면에 가는 베젤 링·12시 눈금·시간만 낮은 휘도로 (번인 방지)

## 크레파스 글리프

- 숫자 0–9: 각 **4가지 변형**(모양·기울기·비율·획 굵기·겹획이 다름)
- 요일 한글 월화수목금토일: 각 3가지 변형.
  76×88 캔버스에 자모 사이를 넉넉히 띄워 그려서, 시계 크기(날짜 줄 37px)로 줄여도
  `목`의 ㅁ·ㄱ·ㅗ 처럼 획이 붙어 뭉개지지 않는다
- 기호: 콜론, 마침표, 쉼표, 괄호, 발자국 — 모두 크레파스 손글씨
- 한 획 안에서도 굵기가 들쭉날쭉하고, 왁스 입자·종이 결이 남아 있다
- 같은 숫자가 한 줄에 두 번 나오면(11:11, 22:22) **서로 다른 변형**을 골라
  폰트 복붙처럼 보이지 않게 한다 (`TextComposer.pickVariants`)

## 걸음수

Wear OS 공식 `ComplicationSlot`(SHORT_TEXT, `SystemDataSources.DATA_SOURCE_STEP_COUNT`)으로
오늘 걸음수를 받아, 시스템 글꼴이 아니라 크레파스 숫자로 직접 그린다.
데이터가 없거나 미리보기일 때는 `4,520`을 보여 준다.

## 저작권

팬 프로젝트다. 포켓몬 이름·캐릭터와 스프라이트의 권리는 Nintendo · Creatures · GAME FREAK에
있고, 스프라이트는 [msikma/pokesprite](https://github.com/msikma/pokesprite)(MIT) 배포본을
쓴다. 상업적 이용·재배포는 하지 않는다. 코드는 자유롭게 참고해도 된다.
