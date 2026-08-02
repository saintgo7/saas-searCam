#!/usr/bin/env python3
"""build.sh 산출물 검증 — 00-README §4-7 자동화.

pandoc은 `---` 구분선을 메타데이터 블록이나 표 구분선으로 오인해도
**경고를 내지 않는다.** 본문이 통째로 사라지거나 표 안에 빨려 들어가도
변환은 exit 0으로 끝난다. 그래서 산출물을 원본과 직접 대조한다.

    python3 verify.py            # compact(제출본) 검증
    python3 verify.py master     # 마스터본 검증

의존: poppler (pdftotext, pdfimages) — `brew install poppler`
"""
import re
import subprocess
import sys
from pathlib import Path

BASE = Path(__file__).resolve().parent
OUT = BASE / "output"

TARGETS = {
    "compact": [
        ("compact/01-사업계획서.md", "01-사업계획서"),
        ("compact/02-기술개발계획서.md", "02-기술개발계획서"),
    ],
    "master": [
        ("01-사업계획서.md", "01-사업계획서-상세"),
        ("02-기술개발계획서.md", "02-기술개발계획서-상세"),
    ],
}

HEADING = re.compile(r"^#{1,4}\s+(.*?)\s*$")
IMAGE = re.compile(r"!\[[^\]]*\]\(([^)]+)\)")
UNRESOLVED = re.compile(
    r"\[[^\[\]]*(?:미정|확인\s*필요|확정\s*필요|확보\s*필요|검토\s*필요"
    r"|결정\s*필요|선정\s*필요|별첨)[^\[\]]*\]"
)
GREEN, RED, YELLOW, NC = "\033[0;32m", "\033[0;31m", "\033[0;33m", "\033[0m"


def norm(s: str) -> str:
    """PDF 추출 텍스트와 대조하기 위한 정규화.

    pdftotext는 줄바꿈을 임의로 넣고 따옴표를 곡선따옴표로 바꾸므로
    공백·강조기호·따옴표를 모두 제거한 뒤 비교한다.
    """
    s = re.sub(r"[*`~\[\]]", "", s)
    s = s.translate(str.maketrans({"“": "", "”": "", "‘": "", "’": "", '"': "", "'": ""}))
    return re.sub(r"\s+", "", s)


def check(md_rel: str, stem: str) -> int:
    md = BASE / md_rel
    pdf = OUT / f"{stem}.pdf"
    docx = OUT / f"{stem}.docx"
    problems = 0

    print(f"\n{stem}")
    for f in (pdf, docx):
        if not f.exists():
            print(f"  {RED}✗{NC} 산출물 없음: {f.name} — build.sh 를 먼저 돌릴 것")
            return 1

    src = md.read_text(encoding="utf-8")
    text = norm(subprocess.run(["pdftotext", "-enc", "UTF-8", str(pdf), "-"],
                               capture_output=True, text=True, check=True).stdout)

    # 1) 본문 흡수·표 삼킴 탐지 — 모든 헤딩이 PDF 안에 살아 있는가
    headings = [m.group(1) for line in src.splitlines() if (m := HEADING.match(line))]
    missing = [h for h in headings if norm(h) and norm(h) not in text]
    if missing:
        problems += 1
        print(f"  {RED}✗{NC} 헤딩 {len(headings)}개 중 {len(missing)}개가 PDF에 없음 "
              f"— 본문이 메타데이터/표에 흡수됐을 수 있음")
        for h in missing[:5]:
            print(f"      - {h}")
    else:
        print(f"  {GREEN}○{NC} 헤딩 {len(headings)}개 전부 PDF에 존재")

    # 2) 이미지 누락 — --resource-path 를 빠뜨리면 조용히 사라진다
    want = len(IMAGE.findall(src))
    got = len(subprocess.run(["pdfimages", "-list", str(pdf)],
                             capture_output=True, text=True, check=True
                             ).stdout.splitlines()) - 2
    if want == got:
        print(f"  {GREEN}○{NC} 도식 {want}개 전부 삽입됨")
    else:
        problems += 1
        print(f"  {RED}✗{NC} 도식 {want}개 참조 → PDF에 {got}개만 삽입 "
              f"— --resource-path 확인")

    # 3) 미확정 플레이스홀더 — 제출 전에는 0이어야 한다
    left = UNRESOLVED.findall(src)
    if left:
        print(f"  {YELLOW}△{NC} 미확정 대괄호 {len(left)}개소 잔존 "
              f"(고유 {len(set(left))}종) — 00-README §3 참조")
    else:
        print(f"  {GREEN}○{NC} 미확정 대괄호 없음")

    return problems


def main() -> int:
    which = sys.argv[1] if len(sys.argv) > 1 else "compact"
    if which not in TARGETS:
        print(f"사용법: python3 verify.py [compact|master]")
        return 2

    problems = sum(check(md, stem) for md, stem in TARGETS[which])
    print()
    if problems:
        print(f"{RED}[verify]{NC} 치명 문제 {problems}건 — 위 항목을 해결하고 재변환할 것")
    else:
        print(f"{GREEN}[verify]{NC} 본문·도식 이상 없음")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
