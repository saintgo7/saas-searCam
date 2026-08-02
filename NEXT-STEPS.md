<!-- P1 우선순위 수정 계획 — saas-searCam Android 앱 -->
# NEXT-STEPS — saas-searCam

P1 프로덕션 안전 점검(2026-07-02) 결과에 **2026-08-02 후속 처리**를 반영한 문서. Kotlin + Jetpack Compose Android 앱(몰래카메라 1차 스크리닝). `app/src/main` 90 Kotlin 파일, 단위 테스트 6파일·`@Test` 90개. 부수 산출물 `server/`(Node.js), `web/`, `docker/`.

## 상태 요약

- 브랜치: `docs/proposal-rnd-plan`.
- 호스트: Apple Silicon(arm64) macOS. Android SDK **미설치**, gradle CLI 미설치, Docker Desktop 동작.

## ~~P1 — Gradle wrapper 미완성~~ → **2026-08-02 해결**

`gradlew` · `gradlew.bat` · `gradle/wrapper/gradle-wrapper.jar` 를 생성해 커밋했다. Docker 컨테이너 안에서 `gradle wrapper --gradle-version 8.2` 가 돌아가며(entrypoint 자동 경로) 소스가 볼륨 마운트되어 있어 산출물이 그대로 호스트에 남았다.

> 걸림돌이었던 것: `docker compose` 가 `error getting credentials` 로 무한 대기했다. macOS credential helper(`credsStore: desktop`) 문제이며, `DOCKER_CONFIG` 를 임시 디렉터리로 돌리고 `DOCKER_HOST=unix://$HOME/.docker/run/docker.sock` 를 지정해 우회했다. (`cli-plugins` 심볼릭 링크를 함께 걸어야 `docker compose` 하위명령이 인식된다.)

## ~~P2 — 실제 테스트 1회 검증~~ → **2026-08-02 해결 (90/90 통과)**

```
./gradlew testDebugUnitTest
→ BUILD SUCCESSFUL in 3m 24s   (90 tests, 0 failures, 0 errors, 0 skipped, 1.02s)
   PortScanner 23 / NoiseFilter 17 / RiskCalculator 15 /
   CalculateRiskUseCase 12 / RunQuickScanUseCase 12 / CrossValidatorImpl 11
```

호스트 macOS(arm64) + JDK 17(Temurin) + AGP 8.2 조합이다. **Android SDK는 이미 설치돼 있었다** — 이전 점검이 `~/Library/Android/sdk` 만 보고 "미설치"로 판단했으나 실제로는 brew cask로 `/opt/homebrew/share/android-commandlinetools` 에 build-tools 34.0.0 · platforms;android-34 가 전부 들어 있었다. `local.properties` 에 `sdk.dir` 만 지정하면 된다(이 파일은 `.gitignore` 대상).

**남은 것 — 커버리지 0건(JaCoCo 미설정), CI 0건, `androidTest` 0건, 컨테이너 재현 빌드 실패.** 즉 현재 통과 기록은 **개발자 호스트 1대에서만 재현**된 것이다.

### 컨테이너 경로가 막힌 이유 (재현성 확보 시 다시 볼 것)

2026-08-02 시도에서 이미지 빌드까지는 성공했으나 리소스 처리 단계에서 멈췄다.

```
AAPT2 aapt2-8.2.2-10154469-linux Daemon #0: Unexpected error output:
  rosetta error: failed to open elf at /lib64/ld-linux-x86-64.so.2
> Task :app:processDebugResources FAILED
```

원인은 코드가 아니라 아키텍처다. **Google은 Linux arm64용 Android build-tools(`aapt2`·`d8`)를 배포하지 않는다.** 따라서 arm64 Mac에서 Linux 컨테이너로 Android를 빌드하려면 x86-64 에뮬레이션이 필요한데, Docker Desktop의 Rosetta 경로가 `aapt2` 실행에 실패한다.

원인은 코드가 아니라 아키텍처다. 남은 선택지는 하나다 — Docker Desktop 설정에서 **"Use Rosetta for x86/amd64 emulation"을 해제하고 재시작**해 QEMU로 폴백시키는 것(GUI 설정이라 사람이 직접 해야 하고, 빌드가 매우 느려진다). 유닛 테스트만 필요하면 호스트 경로로 충분하므로, 컨테이너는 **CI 재현성이 필요해질 때** 다시 보면 된다. CI를 GitHub Actions(x86-64 러너)로 돌리면 이 문제 자체가 발생하지 않는다.

> **계획서 정합성 — 2026-08-02 반영 완료.** 실측에 맞춰 마스터본·압축본 15개소와 `99-검증기록.md` 의 §3-3·§5·예상 질의 **Q11 답변**을 함께 고쳤다. 과장을 막기 위해 전부 "호스트 1회 실행·전건 통과"로 한정하고, 커버리지·CI·컨테이너 재현 빌드가 여전히 0임을 같은 문장에 붙였다.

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
