#!/usr/bin/env bash
# Nâng versionCode/versionName trong app/build.gradle.kts.
#   bump.sh [patch|minor|major|x.y.z]
# Không tham số: version hiện tại chưa phát hành thì giữ nguyên, phát hành rồi thì tăng patch.
set -euo pipefail
cd "$(git -C "$(dirname "$0")" rev-parse --show-toplevel)"

REPO="${RELEASE_REPO:-khuonglnguyen/voz-android}"
GRADLE=app/build.gradle.kts
die() { echo "$*" >&2; exit 1; }

NAME=$(sed -n 's/^ *versionName = "\(.*\)".*/\1/p' "$GRADLE")
CODE=$(sed -n 's/^ *versionCode = \([0-9]*\).*/\1/p' "$GRADLE")
[[ "$NAME" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ && "$CODE" =~ ^[0-9]+$ ]] || die "Không đọc được version trong $GRADLE"

TAGS=$(gh release list --repo "$REPO" --limit 200 --json tagName --jq '.[].tagName') ||
    die "Không đọc được danh sách bản phát hành (đã gh auth login chưa?)"
released() { grep -qxF "v$1" <<<"$TAGS"; }

IFS=. read -r MA MI PA <<<"$NAME"
case "${1:-}" in
    "")
        if ! released "$NAME"; then
            echo "Giữ $NAME ($CODE): bản này chưa phát hành"
            exit 0
        fi
        NEW="$MA.$MI.$((PA + 1))" ;;
    patch) NEW="$MA.$MI.$((PA + 1))" ;;
    minor) NEW="$MA.$((MI + 1)).0" ;;
    major) NEW="$((MA + 1)).0.0" ;;
    *) [[ "$1" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || die "Cách dùng: bump.sh [patch|minor|major|x.y.z]"
       NEW="$1" ;;
esac
[ "$NEW" != "$NAME" ] || die "Đang ở $NAME rồi"
[ "$(printf '%s\n' "$NAME" "$NEW" | sort -V | tail -1)" = "$NEW" ] || die "$NEW thấp hơn bản hiện tại $NAME"
! released "$NEW" || die "$NEW đã phát hành rồi"
released "$NAME" || echo "Lưu ý: $NAME chưa từng phát hành, sẽ bị bỏ qua" >&2

sed -i.bak -E "s/^( *versionCode = )[0-9]+/\1$((CODE + 1))/; s/^( *versionName = )\"[^\"]*\"/\1\"$NEW\"/" "$GRADLE"
rm -f "$GRADLE.bak"
echo "$NAME ($CODE) -> $NEW ($((CODE + 1)))"
