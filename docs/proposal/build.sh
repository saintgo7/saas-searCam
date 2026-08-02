#!/usr/bin/env bash
#
# build.sh - SearCam 계획서 변환 스크립트 (md → DOCX/PDF)
#
# 사용법:
#   ./build.sh [compact|master|all|clean]
#
#   compact - 제출용 압축본만 변환 (기본값)
#   master  - 상세 마스터본만 변환
#   all     - 둘 다
#
# 의존성: pandoc 3.0+, xelatex, Apple SD Gothic Neo(macOS 내장), D2Coding
#
# 주의: 본문에 `---` 구분선이 54개소 있다. pandoc 기본 확장 두 가지가 이를 오해한다.
#   - yaml_metadata_block : 문서 중간 메타데이터 블록으로 오인 → 02는 파싱 실패,
#                           01은 에러 없이 본문을 메타데이터로 흡수(더 위험).
#   - simple_tables       : 표 구분선으로 오인 → 뒤따르는 본문이 한 칸짜리 표 안에
#                           빨려 들어가 한 글자씩 세로로 렌더된다(제5장 전체가 그랬다).
# 따라서 두 확장을 모두 끄고, 메타데이터는 --metadata-file로 넘긴다.
# 이 문서군은 파이프 테이블만 쓰므로 simple/multiline 표는 필요 없다.

set -euo pipefail

DIR="$(cd "$(dirname "$0")" && pwd)"
META="${DIR}/metadata.yaml"
OUT="${DIR}/output"

CYAN='\033[0;36m'; GREEN='\033[0;32m'; RED='\033[0;31m'; NC='\033[0m'
info()    { echo -e "${CYAN}[proposal]${NC} $*"; }
success() { echo -e "${GREEN}[proposal]${NC} $*"; }
error()   { echo -e "${RED}[proposal]${NC} $*" >&2; }

mkdir -p "${OUT}"

# $1: 입력 md, $2: 출력 파일명(확장자 없음), $3: 이미지 기준 디렉토리
convert() {
  local src="$1" name="$2" rsrc="$3"

  if [ ! -f "${src}" ]; then
    error "입력 파일 없음: ${src}"
    return 1
  fi

  info "${name}.docx 생성 중..."
  pandoc "${src}" \
    --metadata-file="${META}" \
    --from=markdown+pipe_tables-yaml_metadata_block-simple_tables-multiline_tables \
    --resource-path="${rsrc}" \
    --toc --toc-depth=3 \
    -o "${OUT}/${name}.docx"

  info "${name}.pdf 생성 중 (xelatex)..."
  pandoc "${src}" \
    --metadata-file="${META}" \
    --from=markdown+pipe_tables-yaml_metadata_block-simple_tables-multiline_tables \
    --resource-path="${rsrc}" \
    --pdf-engine=xelatex \
    --toc --toc-depth=3 \
    -o "${OUT}/${name}.pdf"
  # 폰트·용지·여백은 metadata.yaml이 정본. 여기서 -V로 덮어쓰지 말 것
  # (예전에 -V monofont="Menlo" 가 남아 있어 코드 스팬 안 한글 820자가 PDF에서 누락됐다).

  success "${name} 완료"
}

build_compact() {
  info "── 제출용 압축본 변환 ──"
  convert "${DIR}/compact/01-사업계획서.md"       "01-사업계획서"       "${DIR}/compact:${DIR}"
  convert "${DIR}/compact/02-기술개발계획서.md"   "02-기술개발계획서"   "${DIR}/compact:${DIR}"
}

build_master() {
  info "── 상세 마스터본 변환 ──"
  convert "${DIR}/01-사업계획서.md"       "01-사업계획서-상세"       "${DIR}"
  convert "${DIR}/02-기술개발계획서.md"   "02-기술개발계획서-상세"   "${DIR}"
}

case "${1:-compact}" in
  compact) build_compact ;;
  master)  build_master ;;
  all)     build_compact; build_master ;;
  clean)   rm -rf "${OUT}"; success "output/ 삭제됨" ;;
  *)       error "사용법: ./build.sh [compact|master|all|clean]"; exit 1 ;;
esac

if [ "${1:-compact}" != "clean" ]; then
  echo
  info "산출물:"
  ls -lh "${OUT}"
fi
