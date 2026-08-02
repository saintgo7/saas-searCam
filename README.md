# SearCam — 몰래카메라 탐지 앱

스마트폰만으로 **30초 안에** 숙소·화장실·탈의실의 몰래카메라를 1차 스크리닝하는 Android 앱.

> ⚠️ **솔직한 고지**: 본 앱은 전문 RF 스캐너·NLJD 같은 전용 장비를 대체하지 않는다. "없는 것보다 훨씬 나은 1차 스크리닝 도구"가 정확한 포지셔닝.

- **Repo**: https://github.com/saintgo7/saas-searCam
- **Platform**: Android 8.0+ (API 26+)
- **Language**: Kotlin + Jetpack Compose
- **Status**: Design Complete · Phase 1 Implementation Ready

---

## 배포 (Deployment)

| 환경 | URL |
|------|-----|
| Production | https://cam.abada.co.kr |

### 중계 서버 환경변수 (`server/`)

| 변수 | 필수 | 설명 |
|------|------|------|
| `SEARCAM_REPORT_TOKEN` | ✅ | `POST /api/report` 공유 토큰. **미설정 시 리포트 수신 거부(503)** |
| `SEARCAM_ALLOWED_ORIGINS` | — | CORS 허용 Origin 목록(쉼표 구분). 미설정 시 교차 출처 전면 차단 |
| `SEARCAM_REPORT_RATE_LIMIT` | — | 리포트 수신 분당 허용 횟수 (기본 30) |

Android 앱은 같은 토큰을 `searcam.reportToken` gradle 속성 또는 `SEARCAM_REPORT_TOKEN` 환경변수로 빌드 시 주입한다.

---

## 빠른 시작

```bash
# 1) 클론
git clone https://github.com/saintgo7/saas-searCam.git
cd saas-searCam

# 2) Android Studio로 열기
open -a "Android Studio" .

# 3) 또는 CLI 빌드
./gradlew assembleDebug
./gradlew installDebug   # USB 연결된 기기에 설치
```

---

## 탐지 방식 (현실 기반)

| 영역 | 가능 여부 | 현실적 정확도 | 가중치 |
|------|----------|-------------|--------|
| Wi-Fi 네트워크 스캔 (ARP/mDNS) | ✅ Android | 80~90% (Wi-Fi 카메라 한정) | 50% |
| 플래시 Retroreflection 렌즈 감지 | ✅ 양쪽 | 60~70% | 35% |
| EMF 자기장 감지 | ✅ 양쪽 | 40~60% (단독), 70~75% (교차) | 15% |
| Wi-Fi CSI 분석 | ❌ **불가** | — | — |
| EM 방사 분석 | ❌ **불가** | — | — |
| 열화상 분석 | ❌ **불가** | — | — |

**종합 탐지율**: 3종 교차 검증 시 70~75%, 오탐율 5~10%

---

## 타겟 사용자

| 페르소나 | 상황 | 핵심 니즈 |
|---------|------|----------|
| 여행자 | 에어비앤비, 호텔 체크인 | 30초 빠른 점검 |
| 1인 가구 여성 | 원룸 입주, 공중화장실 | 안심 확인 |
| 출장 직장인 | 모텔, 비즈니스호텔 | 간편한 스캔 |
| 피트니스 이용자 | 탈의실, 샤워실 | Wi-Fi 없이도 점검 |

---

## 프로젝트 구조

```
saas-searCam/
├── CLAUDE.md           # Claude Code 작업 가이드
├── README.md           # 이 파일
├── docs/               # 29개 설계 문서
│   ├── 01-PRD.md
│   ├── 02-TRD.md
│   ├── 03-TDD.md
│   ├── ... (04~28)
│   ├── project-plan.md
│   └── book/           # 기술 서적 원고
├── app/                # Android 앱 소스 (Compose UI)
├── server/             # 백엔드 (선택, 통계용)
└── web/                # 마케팅 사이트 (선택)
```

상세 문서는 [CLAUDE.md](./CLAUDE.md) 의 **문서 참조 가이드** 표 참조.

---

## 아키텍처 (Clean Architecture)

```
ui/          (Compose, ViewModel)
  ↓ (단방향)
domain/      (UseCase, Repository 인터페이스, Model)
  ↓ (단방향)
data/        (Repository 구현, Sensor, Room, Network)
```

- 에러 코드: `E1xxx` (센서) / `E2xxx` (네트워크) / `E3xxx` (권한)
- DI: Hilt
- 비동기: Coroutines + Flow

---

## 탐지 레이어 (교차 검증)

```
Layer 1: Wi-Fi 네트워크 스캔   (가중치 50%)
Layer 2: 렌즈 감지 (Retro + IR) (가중치 35%)
Layer 3: 자기장(EMF) 감지       (가중치 15%)
                ↓
         교차 검증 엔진 → 위험도 0~100
```

---

## 개발 환경

| 항목 | 버전 |
|------|------|
| Kotlin | 1.9+ |
| Android Gradle Plugin | 8.2+ |
| Min SDK | 26 (Android 8.0) |
| Target SDK | 34 (Android 14) |
| Compose BOM | 2024.02+ |
| Hilt | 2.50+ |
| Room | 2.6+ |

권한 요청 (런타임):
- `ACCESS_FINE_LOCATION` — Wi-Fi 스캔
- `ACCESS_WIFI_STATE` — 네트워크 정보
- `CAMERA` — 렌즈 감지
- `BLUETOOTH_SCAN` — BT 카메라 감지 (선택)

---

## 보안 및 개인정보

- 카메라 프레임 데이터: 메모리에서만 처리, 저장 금지
- 네트워크 스캔: 같은 Wi-Fi 네트워크 내로 제한
- 사용자 위치: 디바이스 외부 전송 금지
- 분석 데이터 (선택 옵트인): 익명 집계만, 30일 후 자동 삭제

PIPA 준수. 상세는 `docs/15-legal-compliance.md`, `docs/17-privacy-impact.md` 참조.

---

## 기여

상세 가이드: `docs/16-dev-workflow.md` (TBD)

- 코드 스타일: ktlint
- 테스트 우선 (TDD): docs/18-test-strategy.md
- 커밋 메시지: Conventional Commits (`feat: / fix: / refactor:`)
- PR 전 체크: `./gradlew lintDebug test`

---

## 라이선스

MIT — 자세한 내용은 LICENSE 파일 참조.

---

## 참고 문헌

- LAPD 논문 (ToF/LiDAR 기반 렌즈 감지 정확도 분석)
- Wi-Fi 네트워크 기기 식별 (OUI 매칭) 표준
- OWASP MASVS (Mobile Application Security Verification Standard)

상세 인용은 `docs/29-domain-knowledge.md` 참조.
