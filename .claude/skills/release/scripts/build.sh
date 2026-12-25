#!/usr/bin/env bash
# Test, lint, build bản release đã ký, kiểm tra APK rồi chép vào dist/. Không phát hành gì.
set -euo pipefail
cd "$(git -C "$(dirname "$0")" rev-parse --show-toplevel)"

# Vân tay chứng chỉ của khoá phát hành (thông tin công khai, có trong mọi APK). Khác khoá là máy
# đang dùng app không cài đè được.
CERT=2f0a09bb9565e4166dc3e819857ea812ab5ef5f5cc8f49f2a0f7d6bad1feb838
die() { echo "LỖI: $*" >&2; exit 1; }

[ -f keystore.properties ] || die "thiếu khoá ký, chạy scripts/signing-key.sh pull"
NAME=$(sed -n 's/^ *versionName = "\(.*\)".*/\1/p' app/build.gradle.kts)
CODE=$(sed -n 's/^ *versionCode = \([0-9]*\).*/\1/p' app/build.gradle.kts)

SDK="${ANDROID_HOME:-$(sed -n 's/^sdk\.dir=//p' local.properties 2>/dev/null || true)}"
TOOLS=$(ls -d "${SDK:-$HOME/Android/Sdk}"/build-tools/*/ 2>/dev/null | sort -V | tail -1)
[ -x "${TOOLS}apksigner" ] && [ -x "${TOOLS}aapt2" ] || die "không thấy build-tools trong Android SDK"

# HTML thật của voz cho VozParserTest; tải không được thì test đó tự bỏ qua.
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
UA='Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0 Mobile Safari/537.36'
page() { curl -sfL -m 20 -A "$UA" -o "$TMP/$1.html" "$2" || { rm -f "$TMP/$1.html"; echo "CHÚ Ý: không tải được $2" >&2; }; }
page home https://voz.vn/ &
page forum https://voz.vn/f/chuyen-tro-linh-tinh.17/ &
page feed https://voz.vn/feeds/trending &
page thread https://voz.vn/t/x.1312817/page-2 &
wait

echo "Build $NAME ($CODE)…"
VOZ_FIXTURES="$TMP" ./gradlew testDebugUnitTest lintDebug assembleRelease --parallel --continue --console=plain \
    >"$TMP/gradle.log" 2>&1 || { tail -60 "$TMP/gradle.log" >&2; die "Gradle thất bại"; }

for f in app/build/test-results/testDebugUnitTest/*.xml; do
    sed -nE 's/.*<testsuite name="[^"]*\.([^".]+)" tests="([0-9]+)" skipped="([0-9]+)".*/Test \1: \2 test, bỏ qua \3/p' "$f"
done

APK=app/build/outputs/apk/release/app-release.apk
INFO=$("${TOOLS}aapt2" dump badging "$APK")
grep -q "versionCode='$CODE' versionName='$NAME'" <<<"$INFO" || die "APK không đúng version $NAME ($CODE)"
"${TOOLS}apksigner" verify --print-certs "$APK" | grep -q "SHA-256 digest: $CERT" ||
    die "APK không ký bằng khoá phát hành"

mkdir -p dist
cp "$APK" "dist/VozReader-$NAME.apk"
echo "minSdk $(sed -nE "s/^minSdkVersion:'([0-9]+)'.*/\1/p" <<<"$INFO"), chữ ký đúng khoá phát hành"
echo "Xong: dist/VozReader-$NAME.apk ($(du -h "dist/VozReader-$NAME.apk" | cut -f1))"
