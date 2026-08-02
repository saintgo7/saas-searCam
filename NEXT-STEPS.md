<!-- P1 우선순위 수정 계획 — saas-searCam Android 앱 -->
# NEXT-STEPS — saas-searCam

P1 프로덕션 안전 점검(2026-07-02) 결과에 **2026-08-02 후속 처리**를 반영한 문서. Kotlin + Jetpack Compose Android 앱(몰래카메라 1차 스크리닝). `app/src/main` 90 Kotlin 파일, 단위 테스트 6파일·`@Test` 90개. 부수 산출물 `server/`(Node.js), `web/`, `docker/`.

## 상태 요약

- 브랜치: `docs/proposal-rnd-plan`.
- 호스트: Apple Silicon(arm64) macOS. Android SDK **미설치**, gradle CLI 미설치, Docker Desktop 동작.

## ~~P1 — Gradle wrapper 미완성~~ → **2026-08-02 해결**

`gradlew` · `gradlew.bat` · `gradle/wrapper/gradle-wrapper.jar` 를 생성해 커밋했다. Docker 컨테이너 안에서 `gradle wrapper --gradle-version 8.2` 가 돌아가며(entrypoint 자동 경로) 소스가 볼륨 마운트되어 있어 산출물이 그대로 호스트에 남았다.

> 걸림돌이었던 것: `docker compose` 가 `error getting credentials` 로 무한 대기했다. macOS credential helper(`credsStore: desktop`) 문제이며, `DOCKER_CONFIG` 를 임시 디렉터리로 돌리고 `DOCKER_HOST=unix://$HOME/.docker/run/docker.sock` 를 지정해 우회했다. (`cli-plugins` 심볼릭 링크를 함께 걸어야 `docker compose` 하위명령이 인식된다.)

## P2 — 실제 테스트 1회 검증 (**미완 — 환경 차단**)

**테스트는 여전히 0회 실행이다.** 2026-08-02 시도에서 컨테이너 빌드까지는 성공했으나 리소스 처리 단계에서 멈췄다.

```
AAPT2 aapt2-8.2.2-10154469-linux Daemon #0: Unexpected error output:
  rosetta error: failed to open elf at /lib64/ld-linux-x86-64.so.2
> Task :app:processDebugResources FAILED
```

원인은 코드가 아니라 아키텍처다. **Google은 Linux arm64용 Android build-tools(`aapt2`·`d8`)를 배포하지 않는다.** 따라서 arm64 Mac에서 Linux 컨테이너로 Android를 빌드하려면 x86-64 에뮬레이션이 필요한데, Docker Desktop의 Rosetta 경로가 `aapt2` 실행에 실패한다.

선택 가능한 경로는 둘이다.

| 경로 | 방법 | 성격 |
|---|---|---|
| **호스트 SDK 설치**(권장) | `brew install --cask android-commandlinetools` → `sdkmanager "platforms;android-34" "build-tools;34.0.0"` → `./gradlew testDebugUnitTest` | macOS용 build-tools는 **arm64 네이티브**라 에뮬레이션이 없다. 약 1.5GB |
| Rosetta 비활성 | Docker Desktop 설정에서 "Use Rosetta for x86/amd64 emulation" 해제 후 재시작(QEMU 폴백) | GUI 설정 변경 + 재시작 필요. 빌드가 매우 느려진다 |

테스트↔소스 클래스 매칭은 정적으로 100% 확인돼 있다(RunQuickScanUseCase, CalculateRiskUseCase, CrossValidatorImpl, NoiseFilter, RiskCalculator, PortScanner). 실행 결과만 없다.

> **계획서 정합성** — 기술개발계획서는 "테스트 90건 **작성 완료**, 실행 기록 0건"으로 정직하게 기재돼 있고, 컨테이너 빌드 1회 성공·테스트 리포트를 마일스톤 M1-1로 편성해 두었다. **실측이 생기면 계획서 §3(01) 및 검증기록 §3의 "현재=미측정" 표기와 예상 질의 Q11 답변을 함께 고쳐야 한다.**

## P3 — 테스트/데이터 공백 (미완)

- `app/src/androidTest` **디렉터리 자체가 없다.** 의존성(`compose.ui.test.junit4`, `ui.test.manifest`)은 이미 선언돼 있으므로 파일만 추가하면 된다. 대상 화면은 `SearCamNavHost` 기준 13라우트(home / quickScan / fullScan / lensFinder / irCamera / magnetic / checklist / reportList / reportDetail / settings / onboarding).
  - 다만 계측 테스트는 기기·에뮬레이터가 필요하고, **컴파일 검증조차 P2와 같은 aapt2 벽에 막힌다.** P2 해결이 선행 조건이다.
- README 탐지율 70~75%·오탐 5~10%는 **설계 목표치**이며 실측 근거 없음. 실기기 필드 테스트로 측정·문서화 필요(§11 정직성 — 목표를 실측처럼 쓰지 말 것).

## ~~P4 — 문서 정리~~ → **2026-08-02 부분 해결**

- ~~`docs/27-domain-knowledge.md` 와 `docs/27-oui-database.md` 번호 중복~~ → **해결.** 최초 커밋(`f71ba05`)에 있던 `27-oui-database.md` 가 번호를 유지하고, 나중에 추가된 쪽을 `docs/29-domain-knowledge.md` 로 옮겼다. 참조 3건(README.md · STATUS.md · `docs/proposal/99-검증기록.md`) 동시 갱신.
- `docs/book/chapters-en/` 비어 있음(`metadata-en.yaml`만) — 영문 29챕터 미작성. **미해결.**

## 2026-08-02에 한 일

- P1 해결(wrapper 3파일 생성·커밋), P4 번호 중복 해결.
- P2 시도 → arm64/aapt2 벽 확인. 원인과 두 가지 해결 경로를 위에 기록.
- 별건으로 `docs/proposal/` 계획서 묶음을 커밋하고 pandoc 변환 파이프라인 사고 3건을 수정했다(상세는 커밋 `docs: 정부지원 R&D 계획서 묶음 추가 + pandoc 변환 파이프라인 수정`).
