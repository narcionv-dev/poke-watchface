# 변경 이력 (CHANGELOG)

모든 AI(까바 · 까비 · ChatGPT · Muse · Kling)와 작업자는 변경한 뒤 아래 형식으로 이력을 남깁니다.

### 기록 형식
- **날짜**: YYYY-MM-DD
- **작업 내용**: 무엇을 추가·수정·삭제했는지
- **변경 파일**: 수정/추가된 파일 경로
- **변경 이유**: 어떤 요청·문제를 해결했는지
- **테스트 결과**: 단위 테스트·검증 스크립트·실기기 확인
- **주의사항**: versionCode·서명·남은 이슈

---

## 2026-12-13 (AI 협업 문서 구축)
- **날짜**: 2026-12-13
- **작업 내용**: `AI/` 협업 문서 6종 신설 — 실제 Gradle·`watchface.xml`·`tools/`·워크플로를 근거로 작성
- **변경 파일**: `AI/MASTER.md`, `AI/CURRENT_TASK.md`, `AI/DESIGN.md`, `AI/UX.md`, `AI/TECHNICAL.md`, `AI/CHANGELOG.md`
- **변경 이유**: 까바(화면·모션)·까비(스프라이트·빌드)와 다른 AI가 같은 맥락·보호 규칙을 공유하기 위해
- **테스트 결과**: 문서만 추가 — 앱 코드·리소스·워크플로 무수정(빌드 영향 없음)
- **주의사항**: 리소스 전용 APK라 문서 추가는 서명·versionCode와 무관

---

## 2.3.0 (versionCode 12, PR #7 · 2026-12-10)
- **날짜**: 2026-12-10
- **작업 내용**: 포켓몬 96종(1·2세대) · 16마리 동시 — 무리 다섯(10~11마리) → 여섯(16마리), 반지름 밴드 126~183px, 스프라이트 84px, 잉크 폭 기반 kerning, 숫자 `6` 글리프 보완, 미리보기 GIF 정확한 1.0배속
- **변경 파일**: `app/src/main/res/raw/watchface.xml`, `res/drawable-nodpi/*`, `tools/*`, `app/build.gradle.kts`
- **변경 이유**: 까바 요청 — "포켓몬 종류를 늘려주고 나오는 숫자도 늘려줘"
- **테스트 결과**: `testDebugUnitTest`·`wff_check` 통과, RAM 누수 0건, 병합 `8081772`
- **주의사항**: 같은 debug 키로 서명 → 덮어 설치 가능

## 2.2.3 (versionCode 11)
- **날짜**: 2026-12-10
- **작업 내용**: 시간 숫자 위아래 움직임 확대(진폭 11~12.6px, 오르내림 22~25px), 하단 두 줄 6px 내림, AOD는 정지 유지
- **변경 파일**: `watchface.xml` GENERATED 구역, `tools/wff_gen.py`·`wff_check.py`
- **변경 이유**: 까바 요청 — "글씨 더 크게 움직이게 해줘 위아래로"
- **테스트 결과**: `wff_check` 통과(날씨·걸음수 줄과 겹침 없음)
- **주의사항**: AOD 흔들림 없음 유지

## 2.2.2 (versionCode 10)
- **날짜**: 2026-12-10
- **작업 내용**: 12시간제 기본화(1~9시 앞자리 숨김·세 글자 가운데 정렬), AM/PM 38px, 꾸미기 24시간제 토글, 포켓몬 84px
- **변경 파일**: `watchface.xml`, `tools/gen_assets.py letters`(A·M·P 글리프), `tools/wff_gen.py`
- **변경 이유**: 사용자 요청 — 12시간제 표기
- **테스트 결과**: `testDebugUnitTest`·`wff_check` 통과
- **주의사항**: `hourFormat`이 리터럴 enum이라 12/24시간제를 `Condition`으로 가름

## 2.2 · 2.2.1 (versionCode 8~9)
- **날짜**: 2026-12-10
- **작업 내용**: 모던 픽셀·파스텔 리디자인(시간 110px·캐릭터 84px), 자유 왕복 로밍(반지름 128~178px), 픽셀 아이콘(해·배터리·발도장), 고정 debug 키 도입
- **변경 파일**: `watchface.xml`, `res/drawable-nodpi/*`, `app/build.gradle.kts`, `app/debug.keystore`
- **변경 이유**: 사용자 피드백 — "너무 조잡해", 정통 도트 참고
- **테스트 결과**: PR #1·#2 병합, `Build` 통과
- **주의사항**: 고정 키 도입 전 랜덤 키 APK가 설치돼 있으면 한 번 삭제 필요

## 1.x (v1.0~v1.3)
- **날짜**: 2026-12-10
- **작업 내용**: 픽셀 포켓몬 워치페이스 최초 제작 → 정통 도트(`msikma/pokesprite`) 교체 → WFF v2 전환, 54종·날씨 컴플리케이션·색 선택·배터리 %, `ComplicationSlotBounds` 좌표 버그·`SpriteCache.releaseEvicted()` 수정
- **변경 파일**: `app/src/main/*`, `tools/*`, `legacy/v1-engine/`
- **변경 이유**: Wear OS 5에서 시계 화면 목록에 뜨려면 WFF가 필요
- **테스트 결과**: `testDebugUnitTest` 통과, APK 4회 전달
- **주의사항**: 실기기 확인은 사용자 몫 — 다음 확인 지점
