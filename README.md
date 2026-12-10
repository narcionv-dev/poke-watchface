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
   포켓몬 6–8마리가 주변을 자유롭게 달림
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
    Herd.kt        # 6–8마리 유지, 18–25초마다 일부 교체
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

| 1세대 (13) | 2세대 (11) |
|---|---|
| 피카츄 · 파이리 · 꼬부기 · 이상해씨 · 이브이 · 푸린 · 고라파덕 · 팬텀 · 잠만보 · 구구 · 리자몽 · 잉어킹 · 뮤츠 | 치코리타 · 브케인 · 리아코 · 토게피 · 마릴 · 메리프 · 꼬리선 · 피츄 · 헤라크로스 · 무장조 · 루기아 |

- 3세대 이후는 쓰지 않는다 (`SpeciesCatalogTest`가 검증)
- 한 번에 6–8마리(396→6, 450→7, 그 이상→8), 1·2세대를 3+4 / 4+3으로 섞는다
- 18–25초마다 절반이 점프해 사라지고 새 포켓몬이 0.3–0.5초 간격으로 하나씩 들어온다
- 발밑 그림자, 위아래 바운스, 진행 방향 좌우 반전, 살짝 기울기, 2프레임 달리기
- 중앙 안전 타원(시간·날짜·걸음수)과 원형 경계를 넘지 않는다 (테스트로 60초×30fps 검증)

## 크레파스 글리프

- 숫자 0–9: 각 **4가지 변형**(모양·기울기·비율·획 굵기·겹획이 다름)
- 요일 한글 월화수목금토일: 각 3가지 변형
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
