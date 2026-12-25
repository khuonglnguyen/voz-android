#!/usr/bin/env bash
# Lấy / cất khoá ký bản release trên Cloudflare R2 (bucket riêng tư).
# Máy nào đã `npx wrangler login` vào đúng tài khoản Cloudflare thì lấy khoá về build được.
#
#   scripts/signing-key.sh pull    tải khoá về máy này (không ghi đè khoá đang có)
#   scripts/signing-key.sh push    đưa khoá của máy này lên R2
#   scripts/signing-key.sh check   chỉ kiểm tra bucket có riêng tư không
#
# Đổi nơi cất: SIGNING_BUCKET, SIGNING_PREFIX.
# Đăng nhập nhiều tài khoản Cloudflare thì đặt CLOUDFLARE_ACCOUNT_ID để chọn.
set -euo pipefail
cd "$(dirname "$0")/.."

BUCKET="${SIGNING_BUCKET:-signing-keys}"
PREFIX="${SIGNING_PREFIX:-voz-android}"
FILES=(keystore.properties keystore/voz-release.jks)
export WRANGLER_SEND_METRICS=false WRANGLER_HIDE_BANNER=true npm_config_loglevel=error
umask 077

die() { echo "$*" >&2; exit 1; }
r2() { npx --yes wrangler@4 r2 "$@"; }

# Repo này công khai và ai cũng đọc được tên file ở trên, nên bucket mở công khai là lộ khoá.
# Chỉ cho qua khi wrangler nói rõ là đã tắt; lỗi hay câu trả lời lạ đều coi là không an toàn.
require_private() {
    local url domains
    url=$(r2 bucket dev-url get "$BUCKET" 2>&1) || die "Không kiểm tra được bucket $BUCKET (đã npx wrangler login chưa?)"
    grep -q "Public access via the r2.dev URL is disabled" <<<"$url" ||
        die "Bucket $BUCKET đang mở công khai qua r2.dev: không được để khoá ký ở đây."
    domains=$(r2 bucket domain list "$BUCKET" 2>&1) || die "Không kiểm tra được tên miền của bucket $BUCKET"
    grep -q "There are no custom domains connected" <<<"$domains" ||
        die "Bucket $BUCKET có gắn tên miền riêng, có thể đọc được từ ngoài: không được để khoá ký ở đây."
    echo "Bucket $BUCKET riêng tư."
}

download() { # download <thư mục đích>
    local f
    for f in "${FILES[@]}"; do
        mkdir -p "$1/$(dirname "$f")"
        r2 object get "$BUCKET/$PREFIX/$f" --remote --file "$1/$f" >/dev/null ||
            die "Không tải được $f từ R2 (đã npx wrangler login đúng tài khoản chưa?)"
        [ -s "$1/$f" ] || die "File $f tải về bị rỗng"
    done
}

TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

case "${1:-}" in
    check) require_private ;;
    pull)
        for f in "${FILES[@]}"; do
            [ ! -e "$f" ] || die "Máy này đã có $f, không ghi đè. Muốn lấy lại từ R2 thì chuyển file đó đi chỗ khác trước."
        done
        download "$TMP"
        mkdir -p keystore
        for f in "${FILES[@]}"; do mv "$TMP/$f" "$f"; done
        echo "Đã lấy khoá ký về. Giờ có thể chạy ./gradlew assembleRelease"
        ;;
    push)
        for f in "${FILES[@]}"; do [ -s "$f" ] || die "Máy này không có $f"; done
        require_private
        # Mất khoá là không cập nhật đè được bản đã cài, nên không thay khoá khác đang có trên R2.
        if r2 object get "$BUCKET/$PREFIX/keystore/voz-release.jks" --remote --file "$TMP/old.jks" >"$TMP/log" 2>&1; then
            cmp -s "$TMP/old.jks" keystore/voz-release.jks ||
                die "Trên R2 đang có một khoá KHÁC. Dừng lại, không ghi đè."
        elif ! grep -q "specified key does not exist" "$TMP/log"; then
            die "Không kiểm tra được khoá đang có trên R2"
        fi
        for f in "${FILES[@]}"; do r2 object put "$BUCKET/$PREFIX/$f" --remote --file "$f" >/dev/null; done
        # Tải lại để chắc chắn bản trên R2 giống hệt bản ở máy.
        download "$TMP/verify"
        for f in "${FILES[@]}"; do cmp "$TMP/verify/$f" "$f"; done
        echo "Đã cất khoá ký lên R2: $BUCKET/$PREFIX/"
        ;;
    *) die "Cách dùng: scripts/signing-key.sh pull|push|check" ;;
esac
