<!-- 포트폴리오 스윕 자동 점검 결과를 기록하는 프로젝트 상태 문서 -->
# STATUS — SearCam (몰래카메라 탐지 Android 앱)

> 자동 포트폴리오 스윕(2026-06-14)으로 생성. 검증된 사실만 기재하고, 미검증 항목은 명시한다.

## 목적

스마트폰만으로 숙소·화장실·탈의실의 몰래카메라를 30초 안에 1차 스크리닝하는 Android 앱이다. Wi-Fi 네트워크 스캔(가중치 50%) + 렌즈 Retroreflection/IR 감지(35%) + 자기장(EMF) 감지(15%)를 교차 검증해 위험도 0~100을 산출한다. 전문 RF 스캐너를 대체하지 않는 1차 스크리닝 도구로 포지셔닝되어 있다.

## 현재 상태 (검증됨)

- **구현 단계**: 코드가 설계 단계를 넘어 실제 구현되어 있다. `app/src/main` 기준 Kotlin 90개 파일(전체 96개)이 있으며 ui/domain/data Clean Architecture 레이어, Compose 화면(home/scan/lens/magnetic/report/settings/onboarding/checklist), Hilt DI 모듈, Room DB, 센서/분석 클래스가 모두 존재한다.
- **테스트**: 단위 테스트 6개 파일, `@Test` 메서드 90개. 각 테스트의 대상 클래스(RunQuickScanUseCase, CalculateRiskUseCase, CrossValidatorImpl, NoiseFilter, RiskCalculator, PortScanner)가 모두 `app/src/main`에 실재함을 확인했다(파일 경로 1:1 매칭).
- **git 이력**: 컴파일 오류·Hilt 바인딩·Room TypeConverter·부동소수점 절단 등 실제 빌드 오류를 반복 수정한 흔적이 있다(예: `2c4fd2c toInt()→roundToInt()`, `0af9e97 UseCase @Inject`, `855e1dd Kotlin 컴파일 오류 6건`). 즉 과거 시점에 빌드/테스트가 실제로 돌아간 정황이 강하다(이번 환경에서는 미검증).
- **부수 산출물**: `server/`(Node.js 통계 백엔드, 3파일), `web/`(마케팅/실시간 연동 사이트, 3파일), `docker/`(Android 빌드·테스트 컨테이너 환경 4파일)가 존재한다.
- **문서**: `docs/`에 29개 설계 문서(PRD/TRD/TDD/아키텍처/보안/테스트/CI-CD/법적준수 등)와 기술 서적 원고(`docs/book/`)가 있다. 한국어 챕터 29개 완성, PDF/DOCX 출력물(`docs/book/output/book.pdf` 1.4MB 등) 존재.

## 작동하는 것 vs 작동하지 않는 것 (이번 환경 기준)

### ~~빌드/테스트를 이 환경에서 실행하지 못함~~ → **2026-08-02 실행 완료 (90/90 통과)**

당시 근거였던 세 가지(Android SDK 없음 / `gradle` 미설치 / Gradle wrapper 미완성) 중 앞의 둘은 **관측이 부정확했다.** SDK는 `~/Library/Android/sdk` 가 아니라 **`/opt/homebrew/share/android-commandlinetools`(brew cask)** 에 이미 있었고, build-tools 34.0.0 · platforms;android-34 · platform-tools가 전부 설치돼 있었다. wrapper는 2026-08-02에 생성·커밋했다.

```
./gradlew testDebugUnitTest   # local.properties 에 sdk.dir 지정, JAVA_HOME=temurin-17
→ BUILD SUCCESSFUL in 3m 24s   (90 tests, 0 failures, 0 errors, 0 skipped, 1.02s)
   PortScanner 23 / NoiseFilter 17 / RiskCalculator 15 /
   CalculateRiskUseCase 12 / RunQuickScanUseCase 12 / CrossValidatorImpl 11
```

- **여전히 0인 것**: 커버리지 측정(JaCoCo 미설정), CI 워크플로, `androidTest`, 실기기 필드 검증.
- **컨테이너 경로는 실패한다**: `docker compose run --rm build test` 는 이미지 빌드까지 성공하지만 `processDebugResources` 에서 `aapt2` 가 죽는다(`rosetta error: failed to open elf`). Google이 **Linux arm64용 Android build-tools를 배포하지 않아** arm64 Mac에서는 x86-64 에뮬레이션이 필요한데 Rosetta 경로가 실패하기 때문이다. 따라서 현재 통과 기록은 **호스트 1대에서만 재현된 것**이며 제3자 재현성은 미확보다.

### 정적으로 확인된 것 (실행 없이 검증)

- 테스트 ↔ 소스 클래스 매칭 100% (위 6개 클래스 모두 실재).
- 버전 카탈로그(`gradle/libs.versions.toml`) 완비: AGP 8.2.2, Kotlin 1.9.22, Compose BOM 2024.02, Hilt 2.50, Room 2.6.1, 테스트 의존성(junit/mockk/turbine/coroutines-test) 선언됨.
- `app/build.gradle.kts`에 `testImplementation` 의존성 4종 선언 확인.

## 완성까지 남은 구체적 작업

1. **Gradle wrapper 커밋** (가장 우선): `gradle-wrapper.jar` + `gradlew` + `gradlew.bat`가 저장소에 없다. `gradle wrapper --gradle-version 8.2` 실행 결과를 커밋하면 README의 `./gradlew ...` 명령이 호스트에서도 동작한다. (이번 스윕에서는 gradle 미설치 + 무거운 설치 금지로 보류 — 안전한 후속 작업으로 권장.)
2. **빌드/단위테스트 실제 1회 검증**: `docker compose run --rm build test` 또는 Android Studio로 `testDebugUnitTest` 실행해 90개 테스트 통과 여부를 기록. 현재 STATUS는 "통과 추정"이 아니라 "이 환경 미검증"임을 분명히 한다.
3. **계측 테스트(androidTest) 부재**: `app/src/androidTest`에 Compose UI/계측 테스트가 없다. 핵심 화면 스모크 테스트 추가 권장.
4. **영문 서적 원고 미작성**: `docs/book/chapters-en/`는 비어 있고 `metadata-en.yaml`만 존재한다(최근 커밋 `4691fad`가 한영 병렬 인프라만 추가). 영문 29챕터 작성이 남았다.
5. **실기기 검증 데이터 부재**: README의 탐지 정확도(70~75%, 오탐 5~10%)는 설계 목표치이며 실측 근거 문서는 확인되지 않았다(미검증). 실기기 필드 테스트 결과 수집·문서화 필요.
6. ~~**`docs/27` 중복**: `27-domain-knowledge.md`와 `27-oui-database.md`가 같은 번호를 썼다.~~ **2026-08-02 해결** — 최초 커밋에 있던 `27-oui-database.md`가 27번을 유지하고, 나중에 추가된 쪽을 `docs/29-domain-knowledge.md`로 옮겼다. 참조 3건(README·STATUS·계획서 검증기록) 동시 갱신.

## 이번 스윕에서 한 일

- 사전 WIP 5건을 `claude/sweep-2026-06-13` 브랜치에 체크포인트로 보존: 수정된 `docs/04-system-architecture.md`(Mermaid 의존성 다이어그램 추가), 미추적 `docs/29-domain-knowledge.md`, `.argos/`, `.claude/`, `README.md`. 코드 변경 없음(빌드 실행 불가로 안전한 코드 수정 대상 없음).
- 이 STATUS.md 신규 작성.

---

## English Summary

**SearCam** is an Android (Kotlin + Jetpack Compose) app that screens for hidden cameras in ~30 seconds via three cross-validated layers: Wi-Fi network scan (weight 50%), lens retroreflection/IR detection (35%), and EMF magnetic detection (15%), producing a 0–100 risk score. It is positioned as a first-pass screening tool, not a replacement for professional RF scanners.

**State (verified):** Real implementation, not just design — 90 Kotlin source files under `app/src/main` with full ui/domain/data Clean Architecture layers, Hilt DI, Room DB, and Compose screens. 6 unit-test files with 90 `@Test` methods; every test's target class exists in source (1:1 path match confirmed). Git history shows repeated real build-error fixes, implying the build/tests ran at some past point (not verified in this environment). Also includes a Node.js stats `server/`, a marketing `web/`, a `docker/` Android build/test container, 29 design docs, and a 29-chapter Korean tech book with PDF/DOCX output.

**Build/test in this environment: NOT RUN (na/skip).** This macOS host has no Android SDK (`ANDROID_HOME` unset), no `gradle`, and the **Gradle wrapper is incomplete** — only `gradle-wrapper.properties` is committed; `gradle-wrapper.jar`, `gradlew`, and `gradlew.bat` are missing. Running the build would require multi-hundred-MB downloads, exceeding the sweep time box and the no-heavy-install rule, so it was intentionally skipped. The intended path is `docker compose run --rm build test`, where `docker/entrypoint.sh` regenerates `gradlew` inside the container before running `./gradlew testDebugUnitTest` (also unverified here — building the image downloads the Android SDK).

**Top remaining work:** (1) commit a real Gradle wrapper so `./gradlew` works on the host; (2) run the 90 unit tests once and record actual pass/fail; (3) add instrumented/Compose UI tests (`app/src/androidTest` is empty); (4) write the English book chapters (`docs/book/chapters-en/` is empty); (5) gather real-device accuracy data (the 70–75% figures are design targets, unverified); (6) resolve the duplicate `docs/27-*` numbering.

## Book / Paper Outline

A book is already substantially written (`docs/book/`, 29 Korean chapters + appendices A–E, with `book.pdf`/`book.docx` output). A **technical paper** is also writable from existing material:

- **Title (draft):** "SearCam: A Smartphone-Only Multi-Layer Cross-Validation Approach to Hidden-Camera Screening"
- **1. Introduction / Problem** — material in `docs/01-PRD.md`, `docs/10-user-research.md`, `docs/book/chapters/ch01-problem-discovery.md`.
- **2. Threat Model & Domain** — `docs/29-domain-knowledge.md`, `docs/27-oui-database.md` (camera-vendor OUI matching).
- **3. Method (3-layer cross-validation)** — `RiskCalculator`/`CrossValidatorImpl` source + `docs/04-system-architecture.md`, `docs/05-data-flow.md`. Scoring rubric is concrete (MAC +40, RTSP/554 +30, ONVIF/3702 +20, HTTP +15, hostname keyword +15, mDNS _rtsp +25; cap 100; camera threshold 40) and already test-encoded.
- **4. Implementation** — Clean Architecture + Hilt + Room + CameraX + Compose; `docs/02-TRD.md`, `docs/03-TDD.md`.
- **5. Evaluation** — **gap**: only unit tests exist (logic verification). Detection-rate/false-positive claims (70–75% / 5–10%) are design targets with no field-test evidence found. A credible paper requires a real-device study; until then these must be labeled as targets, not results (§11 paper-integrity).
- **6. Privacy/Legal/Limitations** — strong existing material: `docs/14-security-design.md`, `docs/15-legal-compliance.md`, `docs/17-privacy-impact.md`; honest limitation framing already in README.
- **7. Conclusion / Future work** — Phase 2/3 in `docs/project-plan.md`.

**Honest caveat for any paper:** the empirical evaluation section is currently unsupported by measured data; do not present design targets as measured results.
