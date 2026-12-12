# 현재 작업 지시서 (CURRENT_TASK)

작업은 **ChatGPT(기획/지시) → Muse(디자인) → 까바(모션·화면) / 까비(스프라이트·빌드) → 검증 → GitHub 저장 → 실기기 확인** 순서로 이 문서를 기준으로 전달하고 결과를 기록합니다.

---

## Task
- (대기 중 — 다음 작업 요청 시 작성)

## Goal
- (이 작업으로 달성하려는 사용자 목표)

## Requirements
- (구체적 요구사항 1)
- (구체적 요구사항 2)

## Do Not
- WFF v2 리소스 전용 구조(`hasCode="false"`·`format.version=2`) 깨기 금지
- 96종·16마리·16초 교대·AOD 정지 등 기존 움직임 규칙 임의 변경 금지
- 3세대 이후 포켓몬·라이선스 미확인 자산 추가 금지
- `app/debug.keystore` 교체·삭제 금지(덮어 설치가 깨짐)
- 서명 암호·PAT·API 키 기재 금지

## Files to modify
- `예: app/src/main/res/raw/watchface.xml` (GENERATED 구역은 `tools/wff_gen.py`로)
- `예: tools/*.py` (스프라이트·글리프·배경·검증)
- `예: app/build.gradle.kts` (versionCode·versionName)
- `AI/CHANGELOG.md`

## Acceptance Criteria
- [ ] `./gradlew testDebugUnitTest` 통과(WFF 패키지 검사)
- [ ] `python3 tools/wff_check.py` 통과 — 반지름 126~183 · 잉크 가장자리 · 60초 연속성 · scaleX
- [ ] APK에 `classes.dex` 0개, `format.version=2` 확인
- [ ] RAM 누수 점검 결과 기록
- [ ] 갤럭시 워치5 시계 화면 목록에 표시·덮어 설치 확인

## Test Result
- (실행한 명령과 결과, APK 버전·서명 지문, 미리보기 경로를 기록)

## Final Result
- (최종 커밋 해시, 병합 PR, 전달한 APK 파일명과 versionCode, 남은 주의사항)

---

## 마지막 완료 작업 (2.3.0 · versionCode 12)

- **Task**: 포켓몬 96종 확장 · 16마리 동시
- **커밋**: PR #7 병합 `8081772` (`main`)
- **내용**: 1·2세대 42종 추가(총 96종), 무리 다섯(10~11마리) → 여섯(16마리), 반지름 밴드 126~183px, 스프라이트 84px, 잉크 폭 기반 kerning, 숫자 `6` 글리프 보완
- **Test Result**: `testDebugUnitTest` 통과, `wff_check` 통과, RAM 누수 0건, 같은 debug 키로 서명
- **남은 것**: 실기기(갤럭시 워치5)에서 96종 순환·16마리 밀도·겹침이 어떤지 사용자 확인 대기
- **후속 사양 대기**: 시간 글씨 위아래 움직임(2.2.3) 이후 추가 요청은 오지 않음
