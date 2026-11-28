#!/bin/sh
set -eu
cd "$(dirname "$0")"
archive="../SPC2401-CampusGradeCrew.zip"
rm -f "$archive"
zip -qr "$archive" . -x ".git/*" "build/*" "*.class" "*.zip" \
    "report.pdf" "github-member-commit-guide.pdf" \
    "docs/report.pdf" "docs/github-member-commit-guide.pdf"
printf 'Package created: %s\n' "$(cd .. && pwd)/SPC2401-CampusGradeCrew.zip"
