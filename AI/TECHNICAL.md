# 포켓몬 러닝 워치페이스 기술 구조 (TECHNICAL)

저장소의 실제 Gradle·매니페스트·`watchface.xml`·`tools/`·워크플로에서 확인된 사양만 기록합니다.

---

## 1. 플랫폼 · 빌드

- **Watch Face Format v2** 리소스 전용 APK — Kotlin/Java 플러그인 없음, `android:hasCode="false"`.
- `applicationId/namespace com.kkabi.pokewatchface` · `minSdk 33`(Wear OS 4) · `targetSdk/compileSdk 34` · Java 17.
- `versionCode 12` · `versionName 2.3.0`.
- debug 빌드는 **R8 축소를 켜서** 남는 R 클래스까지 지워 `classes.dex`가 만들어지지 않게 한다. `buildConfig = false`.
- 서명: 저장소에 함께 둔 고정 **debug 키**(`app/debug.keystore`, 표준 공개 테스트 키)로 로컬·CI가 같은 서명을 만든다. release 서명에는 쓰지 않는다.

---

## 2. 구조

```text
app/src/main/
├── AndroidManifest.xml            hasCode=false · format.version=2 · standalone
├── res/raw/watchface.xml          ★ 레이아웃·데이터식·애니메이션 (GENERATED 구역 포함)
├── res/xml/watch_face_info.xml    시계 화면 목록 미리보기 포인터
├── res/drawable-nodpi/            WFF가 읽는 그림 (현재 285개 파일)
│   ├── spr_<종>_<프레임>.png      1·2세대 96종 × 2프레임, 84px
│   ├── glyph_*.png                크레파스 숫자 4변형·요일 3변형·알파벳 A/M/P
│   └── bg_grass_v0.png            잔디 배경(꾸미기)
├── res/drawable/                  preview.png·ic_launcher
└── app/debug.keystore             고정 debug 서명 키

app/src/test/java/.../WffSkeletonTest.java   WFF 패키지 검사(리소스 참조·이름 규칙·글리프 상자·manifest)
legacy/v1-engine/                  v1.3 Kotlin 엔진·WallpaperService (빌드 제외, 참고용)
preview/                           JVM(Java2D) 미리보기
docs/WFF-SKELETON.md               까바 쪽 확장 안내
tools/
  wff_gen.py                       ★ 포켓몬 무대·시간 숫자 5칸·AM/PM을 watchface.xml에 채움
  wff_pack.py                      assets-src → drawable-nodpi (글리프 97px 상자 정규화)
  wff_check.py                     ★ 식을 실제 계산해 반지름·연속성·scaleX·겹침 검사
  wff_preview.py                   watchface.xml과 같은 계산으로 미리보기 PNG 생성
  gen_assets.py · sprites.py · glyphs.py · glyph_check.py   그림 생성·검사
  assets-src/                      원본 스프라이트·글리프·배경
```

---

## 3. watchface.xml

- `<WatchFace>` 안에 다이얼·`pokemon_stage`·`text_layer`·`time_layer`·상태줄·걸음수·꾸미기(`UserConfigurations`).
- 데이터식: `[HOUR_1_12]`/`[HOUR_0_23]`, `[MINUTE]`, `[SECOND]`, `[SECOND_MILLISECOND]`, `[MONTH]`·`[DAY]`·`[DAY_OF_WEEK]`, `[WEATHER.TEMPERATURE]`, `[BATTERY_PERCENT]`, `[STEP_COUNT]`, `[AMPM_STRING]`.
- 시간 숫자는 자리(PartText/PartImage)마다 따로 그려 `tintColor`와 `x`·`y`·`angle` 애니메이션을 준다. 12/24시간제는 리터럴 enum 차이 때문에 `Condition`으로 두 벌을 가른다.
- 꾸미기: `BooleanConfiguration hour24`, `BooleanConfiguration grassBg`, 시간 색 선택(파스텔/화이트).
- AOD는 별도 `Aod` 레이아웃 — 포켓몬·배경·흔들림 숨김, 저휘도 단색 시간.
- **GENERATED 구역은 `tools/wff_gen.py`로만 채운다.** 손으로 고치면 다음 생성에서 덮어써진다.

---

## 4. 빌드 · 검증

```bash
./gradlew testDebugUnitTest      # WFF 패키지 검사
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
python3 tools/wff_pack.py        # 그림 원본 → drawable-nodpi 재패킹
python3 tools/wff_gen.py         # watchface.xml GENERATED 구역 재생성
python3 tools/wff_preview.py     # 미리보기 PNG 재생성
python3 tools/wff_check.py       # 무대 식 검사 (반지름 126~183 · 잉크 가장자리 · 60초 연속성 · scaleX)
```

APK가 WFF 규격인지:

```bash
java -jar wff-validator.jar 2 app/src/main/res/raw/watchface.xml   # 공식 검증기
aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk | head # format.version=2
unzip -l app/build/outputs/apk/debug/app-debug.apk | grep -c classes.dex  # 0
apksigner verify --print-certs app/build/outputs/apk/debug/app-debug.apk  # 덮어 설치용 같은 서명
```

- CI(`.github/workflows/build.yml`): JDK 17 → Android SDK 확인(android-34 없을 때만 설치) → `testDebugUnitTest` → `assembleDebug` → 테스트 리포트·`app-debug-apk` 아티팩트 업로드. `main` 푸시·PR·수동 실행.
- CI에는 서명 지문 강제 검사가 없다 — 서명 고정은 저장소의 `app/debug.keystore`가 담당한다. 새 APK가 기존 것을 덮어쓰지 못하면(설치 거부) 서명이 달라졌는지 먼저 확인한다.

---

## 5. 설치 (갤럭시 워치5)

- 워치 개발자 옵션 → 무선 디버깅 ON. 워치와 폰 같은 Wi-Fi.
- 폰의 Wear Installer 2 / Bugjaeger에서 워치 IP·페어링 포트·6자리 코드로 연결 → **Custom APK** 전송.
- `INSTALL_FAILED_UPDATE_INCOMPATIBLE`이면 이전에 다른 키로 서명된 APK가 설치된 것이므로 한 번 삭제 후 설치한다.

---

## 6. 주의

- `res/drawable-nodpi` 밖에 그림을 두면 WFF가 읽지 못한다.
- 스프라이트·글리프 크기·이름 규칙은 `WffSkeletonTest`와 `glyph_check.py`가 검사한다. 새 캐릭터를 넣으면 두 검사를 통과해야 한다.
- 시간식·주파수 규칙(6°/s 배수, 60의 약수 주기)을 깨면 분·시 경계에서 위치가 튄다 — `wff_check.py`가 잡는다.
- 빌드 후 RAM 누수 점검: 비트맵 캐시(`SpriteCache.releaseEvicted()`), `onDestroy` 정리, 리시버·스코프, `onRender` 루프 내 할당.
