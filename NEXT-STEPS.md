<!-- P1 우선순위 수정 계획 — saas-searCam Android 앱 -->
# NEXT-STEPS — saas-searCam

P1 프로덕션 안전 점검(2026-07-02) 결과. Kotlin + Jetpack Compose Android 앱(몰래카메라 1차 스크리닝). `app/src/main` 90 Kotlin 파일, 단위 테스트 6파일·`@Test` 90개. 부수 산출물 `server/`(Node.js), `web/`, `docker/`.

## 상태 요약
- 브랜치: `claude/maxburn-audit2-2026-06-14`, 작업 트리 clean.
- 이 macOS 호스트에 Android SDK·gradle 없음 → 빌드/테스트 이 환경 미실행(설계상 `docker compose run --rm build test` 경로).

## P1 — Gradle wrapper 미완성 (최우선, heldForReview)
`gradle/wrapper/gradle-wrapper.properties`만 커밋돼 있고 **`gradle-wrapper.jar`·`gradlew`·`gradlew.bat`가 없다.** 따라서 README의 `./gradlew assembleDebug` / `./gradlew test`가 호스트에서 바로 안 돈다.
- 조치: `gradle wrapper --gradle-version 8.2` 실행 결과(jar+스크립트) 커밋. 이 점검에서는 gradle 미설치라 실행 보류(도구 설치 필요, held). 바이너리(`gradle-wrapper.jar`) 추가는 자명한 안전 수정 범위를 벗어나므로 여기 기록만 함.
- 참고: `docker/entrypoint.sh`가 컨테이너 내에서 `gradlew`를 재생성하므로 Docker 경로는 wrapper 없이도 동작.

## P2 — 실제 테스트 1회 검증
- `docker compose run --rm build test` 또는 Android Studio로 `testDebugUnitTest` 실행해 90개 테스트 실측 pass/fail 기록. 현재 STATUS는 "이 환경 미검증"으로 정직 표기 중.
- 테스트↔소스 클래스 매칭은 정적으로 100% 확인됨(RunQuickScanUseCase, CalculateRiskUseCase, CrossValidatorImpl, NoiseFilter, RiskCalculator, PortScanner).

## P3 — 테스트/데이터 공백
- `app/src/androidTest` 비어 있음 — 핵심 화면(home/scan/lens/magnetic/report) Compose 스모크 테스트 추가.
- README 탐지율 70~75%·오탐 5~10%는 **설계 목표치**이며 실측 근거 없음. 실기기 필드 테스트로 측정·문서화 필요(§11 정직성 — 목표를 실측처럼 쓰지 말 것).

## P4 — 문서 정리
- `docs/27-domain-knowledge.md`(미추적 이력)와 `docs/27-oui-database.md`가 같은 번호 사용 — 번호 재정렬 또는 의도 확인.
- `docs/book/chapters-en/` 비어 있음(`metadata-en.yaml`만) — 영문 29챕터 미작성.

## 이번 점검에서 한 일
- 이 NEXT-STEPS.md 작성·커밋. 코드/빌드 변경 없음(빌드 실행 불가, 안전한 코드 수정 대상 없음). `.gitignore`는 이미 gradle wrapper 외 필요 항목 커버.
