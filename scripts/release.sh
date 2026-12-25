#!/usr/bin/env bash
# Build bản release rồi đăng APK + update.json lên GitHub Releases của repo.
# App đọc update.json của bản mới nhất để biết có bản mới.
#
# Cách dùng (nhớ tăng versionCode/versionName trong app/build.gradle.kts trước):
#   scripts/release.sh "Ghi chú thay đổi của bản này"
set -euo pipefail
cd "$(dirname "$0")/.."

REPO="${RELEASE_REPO:-khuonglnguyen/voz-android}"
NOTES="${1:-}"

# Bản cập nhật phải ký cùng khoá với bản đã cài, nên không cho phát hành bằng debug key.
[ -f keystore.properties ] || { echo "Thiếu keystore.properties: chạy scripts/signing-key.sh pull để lấy khoá ký" >&2; exit 1; }

VERSION_NAME=$(sed -n 's/^ *versionName = "\(.*\)".*/\1/p' app/build.gradle.kts)
VERSION_CODE=$(sed -n 's/^ *versionCode = \([0-9]*\).*/\1/p' app/build.gradle.kts)
[ -n "$VERSION_NAME" ] && [ -n "$VERSION_CODE" ] || { echo "Không đọc được version" >&2; exit 1; }
TAG="v$VERSION_NAME"
APK_NAME="VozReader-$VERSION_NAME.apk"

if gh release view "$TAG" --repo "$REPO" >/dev/null 2>&1; then
    echo "Đã có bản $TAG trên $REPO, hãy tăng versionCode/versionName trước" >&2
    exit 1
fi

./gradlew assembleRelease
mkdir -p dist
cp app/build/outputs/apk/release/app-release.apk "dist/$APK_NAME"

VERSION_CODE="$VERSION_CODE" VERSION_NAME="$VERSION_NAME" NOTES="$NOTES" \
URL="https://github.com/$REPO/releases/download/$TAG/$APK_NAME" \
python3 -c 'import json, os; print(json.dumps({
    "versionCode": int(os.environ["VERSION_CODE"]),
    "versionName": os.environ["VERSION_NAME"],
    "url": os.environ["URL"],
    "notes": os.environ["NOTES"],
}, ensure_ascii=False, indent=2))' > dist/update.json

gh release create "$TAG" "dist/$APK_NAME" dist/update.json \
    --repo "$REPO" --title "Voz Reader $VERSION_NAME" --notes "${NOTES:-Voz Reader $VERSION_NAME}"

echo "Đã phát hành $TAG (versionCode $VERSION_CODE) lên https://github.com/$REPO/releases"
