#!/usr/bin/env python3
import re
import shutil
import subprocess
import tempfile
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "docs" / "github-member-commit-guide.html"
OUTPUT = ROOT / "github-member-commit-guide.pdf"


def main() -> None:
    soffice = shutil.which("soffice")
    pdfunite = shutil.which("pdfunite")
    if not soffice or not pdfunite:
        raise SystemExit("Building the member guide PDF requires LibreOffice (soffice) and pdfunite.")

    html = SOURCE.read_text(encoding="utf-8")
    style_match = re.search(r"<style>(.*?)</style>", html, flags=re.DOTALL)
    if not style_match:
        raise SystemExit(f"No stylesheet found in {SOURCE}")
    stylesheet = style_match.group(1)
    stylesheet += "\n.page, .member { page-break-before: auto !important; break-before: auto !important; }\n"
    sections = re.findall(r'<section class="([^"]+)">(.*?)</section>', html, flags=re.DOTALL)
    if not sections:
        raise SystemExit(f"No content sections found in {SOURCE}")

    with tempfile.TemporaryDirectory(prefix="campusgrade-guide-") as temp_name:
        temp = Path(temp_name)
        pdfs = []
        for index, (class_name, content) in enumerate(sections):
            page_html = (
                "<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\">"
                f"<style>{stylesheet}</style></head><body>"
                f"<section class=\"{class_name}\">{content}</section></body></html>"
            )
            input_path = temp / f"part-{index:02}.html"
            input_path.write_text(page_html, encoding="utf-8")
            result = subprocess.run(
                [soffice, "--headless", "--convert-to", "pdf", "--outdir", str(temp), str(input_path)],
                check=False,
                capture_output=True,
                text=True,
            )
            page_pdf = temp / f"part-{index:02}.pdf"
            if result.returncode != 0 or not page_pdf.is_file():
                raise SystemExit(
                    f"Could not convert guide section {index + 1}:\n{result.stdout}\n{result.stderr}"
                )
            pdfs.append(page_pdf)

        subprocess.run(
            [pdfunite, *(str(pdf) for pdf in pdfs), str(OUTPUT)],
            check=True,
            capture_output=True,
            text=True,
        )
    print(f"Member-by-member GitHub guide written to {OUTPUT}")


if __name__ == "__main__":
    main()
