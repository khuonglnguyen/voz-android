---
name: release
description: Nâng version và build bản release đã ký của Voz Reader, có thể kèm phát hành lên GitHub Releases. Dùng khi người dùng gõ /release hoặc bảo "nâng ver", "lên bản mới", "build release", "ra bản mới", "phát hành".
argument-hint: "[patch|minor|major|x.y.z] [publish]"
---

# Nâng version và build release

Tham số người dùng đưa: `$ARGUMENTS`

Mặc định dừng ở **file APK đã ký, chạy test xong, đã commit số bản**. Chỉ push và phát hành khi người dùng nói rõ
(tham số `publish`, "phát hành", "đăng lên"), vì phát hành là mọi máy đang cài app sẽ được mời cập nhật ngay.

Mọi lệnh chạy từ thư mục gốc của repo. Trả lời và viết commit bằng tiếng Việt.

## 1. Xem tình trạng

```bash
git fetch -q --tags origin && git status -sb
git log --oneline "$(git describe --tags --abbrev=0 origin/main)"..HEAD   # các commit sẽ vào bản này
```

- Nhánh bị tụt sau `origin/main` thì báo người dùng trước khi làm tiếp.
- Phải đứng ở `main`; repo này commit thẳng vào main, không tạo nhánh.
- Còn thay đổi chưa commit: nói cho người dùng biết đó là gì và hỏi có đưa vào bản này không. Đừng tự gộp vào commit
  nâng version.
- Thiếu `keystore.properties`: chạy `scripts/signing-key.sh pull` (cần `npx wrangler login`; người dùng phải tự đăng
  nhập). Không bao giờ build bản phát hành bằng debug key, không in nội dung hai file khoá ra màn hình.

## 2. Nâng version

```bash
.claude/skills/release/scripts/bump.sh [patch|minor|major|x.y.z]
```

Script tăng `versionCode` thêm 1 và đổi `versionName`. Không có tham số: nếu version đang ghi trong code chưa phát hành
thì giữ nguyên (đã nâng từ trước), phát hành rồi thì tăng patch.

Người dùng không nói mức nào thì xem các commit từ bản trước: sửa lỗi, tính năng nhỏ là `patch`; đổi lớn về giao diện
hoặc nâng `minSdk` là `minor`. Tự chọn rồi nói lý do, không cần hỏi.

## 3. Build và kiểm tra

```bash
.claude/skills/release/scripts/build.sh
```

Chạy unit test (kèm test parser trên HTML tải mới từ voz), lint, `assembleRelease`, rồi kiểm tra APK đúng version và
đúng chữ ký, chép vào `dist/`. Mất khoảng một đến hai phút, đặt timeout 10 phút.

- Có lỗi thì dừng và báo kèm log. Không bỏ qua test để build cho xong.
- `VozParserTest` hỏng mà parser không đổi: thường là voz vừa đổi giao diện web, tức app đang hỏng thật với người dùng.
- Báo không tải được HTML: test parser bị bỏ qua, phải nói rõ điều đó trong phần tổng kết.

## 4. Commit số bản

Chỉ khi `app/build.gradle.kts` có đổi, và commit riêng file đó:

```bash
git commit -m "Lên bản X.Y.Z" -- app/build.gradle.kts
```

Thêm dòng ghi công theo quy định của phiên làm việc nếu có.

## 5. Phát hành (chỉ khi được yêu cầu)

1. Viết ghi chú: vài gạch đầu dòng tiếng Việt, nói điều người dùng app thấy được, bỏ chuyện nội bộ như dọn code.
   Mẫu: `- Chạm vào ảnh lỗi trong bài để tải lại`.
2. So `minSdk` với bản trước. Nếu nâng thì cảnh báo: phần cập nhật trong app không kiểm tra phiên bản Android, nên máy
   cũ vẫn được mời tải bản không cài được.
3. Cho người dùng xem version, ghi chú và các commit sắp push. Nếu họ chưa duyệt đúng những thứ này thì hỏi trước.
4. Push rồi phát hành. Tag được tạo trên nhánh main ở GitHub, nên phải push trước:

```bash
git push origin main && scripts/release.sh "ghi chú"
```

5. Kiểm tra app sẽ thấy bản mới:

```bash
curl -sL https://github.com/khuonglnguyen/voz-android/releases/latest/download/update.json
```

Không xoá, không ghi đè bản đã phát hành. Phát hành nhầm thì sửa rồi ra bản có `versionCode` cao hơn.

## Tổng kết cho người dùng

Version cũ → mới, đường dẫn APK trong `dist/`, kết quả test, đã commit / push / phát hành tới đâu. Nếu chưa phát hành
thì hỏi có muốn phát hành không.
