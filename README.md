# Voz Reader

Ứng dụng Android (Kotlin + Jetpack Compose) để **đọc voz.vn ở chế độ khách**: giao diện Material 3 Expressive của Android 17, không quảng cáo, không cần đăng nhập. Cần Android 15 trở lên.

> Ứng dụng không chính thức. Voz không có API công khai cho khách nên app tải trang HTML và bóc tách bằng Jsoup. Khi voz đổi giao diện web, có thể phải sửa parser (`data/parser`).

## Tính năng

- **Bảng tin**: Nổi bật / Thịnh hành / Mới (lấy từ `/feeds/*`, có ảnh và đoạn xem trước, lượt Ưng/Gạch) và Bài mới (`/whats-new/posts`). Cuộn vô tận, kéo để làm mới. Chọn được mục hiện ra khi mở app và kiểu hiện thread (thẻ lớn / gọn) trong Menu > Bảng tin.
- **Của bạn**: mục gộp thread của các box đã ghim, thread vừa có trả lời đứng trước. Mỗi lượt tải tối đa 5 box, ghim nhiều hơn thì cuộn xuống sẽ tới các box còn lại.
- **Theo dõi**: thread có từ khoá quan tâm trong tiêu đề, hoặc do người đang theo dõi lập, được gắn nhãn; trong thread, bài của người đó cũng có nhãn. Chỉ lưu trên máy, không gửi thông báo. Quản lý trong Menu > Đang theo dõi.
- **Nhấn giữ thread** ở bảng tin và box: lưu, chia sẻ, theo dõi hoặc ẩn người đăng, quan tâm hoặc chặn từ khoá, ẩn box khỏi Bảng tin.
- **Box**: danh sách chuyên mục → danh sách thread của từng box. Nhấn giữ một box (hoặc bấm nút ghim trong box) để ghim lên đầu.
- **Đọc thread**: mỗi bài là một card với avatar, quote thu gọn được, spoiler, code, smilie inline, video YouTube, link preview, cảm xúc. Thanh chuyển trang (đầu/trước/sau/cuối, nhảy tới trang). Bấm vào quote để nhảy tới bài gốc.
- **Xem ảnh toàn màn hình**: vuốt giữa các ảnh của trang, chụm hoặc nhấp đúp để phóng to, lưu ảnh gốc về máy (`Pictures/Voz Reader`).
- **Lưu thread** (Room): nhớ trang đang đọc dở để mở lại đúng chỗ. Vuốt sang ngang để xoá, có nút Hoàn tác.
- **Đã lưu có bài mới**: mỗi lần vào app, 20 thread lưu hoặc đọc gần nhất trong mục Đã lưu được kiểm tra lại; thread có bài mới hiện ngay đầu Bảng tin kèm số bài mới, mở ra đọc thì tự rời khỏi nhóm. Không chạy nền, không gửi thông báo.
- **Lịch sử đọc**: tự ghi lại mọi thread đã mở kèm chỗ đọc dở. Trên bảng tin và box, thread đã đọc bị làm mờ, thread có bài mới hiện nhãn "+N bài mới". Mở thread ra có vạch "Bài mới từ đây" ở đúng bài đầu tiên chưa đọc.
- **Xem trả lời**: cuối bài có nút "N trả lời" mở danh sách các bài trích dẫn bài đó (tính trong các trang đang hiện).
- **Ẩn người dùng**: bài của người bị ẩn thu lại thành một dòng, chạm để xem; thread họ lập không hiện ở bảng tin và box. Quản lý trong Menu > Người dùng đã ẩn.
- **Chặn từ khoá**: thread có từ bị chặn trong tiêu đề không hiện ở bảng tin và box (khớp nguyên từ, phân biệt dấu). Quản lý trong Menu > Từ khoá đã chặn.
- **Ẩn box khỏi Bảng tin**: thread của box bị ẩn không hiện ở các bảng tin chung; mở thẳng box hoặc ghim vào mục Của bạn thì vẫn xem được. Quản lý trong Menu > Box đã ẩn khỏi Bảng tin.
- **Tóm tắt thread bằng AI** (mở thread > ⋮ > Tóm tắt bằng AI): dùng được ngay, không cần API key, nhờ 9 model miễn phí của Kilo, Vireonix và flm, cái này hết lượt thì tự sang cái khác (giới hạn lượt theo IP, nội dung gửi lên có thể bị lưu lại để cải thiện AI). Muốn nhanh và ổn định hơn thì vào Menu chọn Gemini, DeepSeek, OpenRouter hoặc Groq rồi nhập key của bạn. Mức độ tóm tắt chỉnh được: Nhanh (3 trang), Vừa (5), Kỹ (10), Cả thread (tối đa 30); thread dài hơn thì đọc trang đầu và các trang cuối. Nội dung bài (không kèm tên người viết) được gửi thẳng tới nhà cung cấp đã chọn; key chỉ lưu trên máy. Kết quả tự lưu trên máy theo từng thread (10 bản mới nhất, không đưa vào bản sao lưu Google): mở lại là thấy ngay không tốn lượt, xem lại được các bản cũ.
- **Tìm trong Đã lưu và Lịch sử**: tìm ngay trên máy theo tiêu đề, box, người đăng; gõ không dấu cũng ra.
- **Nhấn giữ bài viết**: sao chép nội dung, chọn một phần văn bản, sao chép/chia sẻ link bài, theo dõi hoặc ẩn người viết, xem trang cá nhân.
- Thanh tiêu đề và thanh chuyển trang nổi tự ẩn khi cuộn, nút nổi lên đầu / xuống cuối, khung xương (skeleton) khi đang tải.
- **Tìm kiếm**: voz bật Cloudflare cho trang tìm kiếm, app mở WebView để xác minh một lần, sau đó chép cookie về cho phần tải trang. Nếu voz không cho khách tìm, có nút "Tìm bằng Google". Nhớ 20 từ khoá tìm gần nhất.
- **Màu theo hình nền** (Material You), theo hệ thống / sáng / tối / Sepia, nền đen AMOLED, chỉnh cỡ chữ, xoá bộ nhớ đệm.
- Mở link `voz.vn/t/...` từ app khác bằng Voz Reader.

## Build

Cần JDK 17+ (đã thử với JDK 21) và Android SDK (compileSdk 37).

```bash
./gradlew assembleDebug        # APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug         # cài lên máy đang kết nối
```

Hoặc mở thư mục này bằng Android Studio.

Test parser trên HTML thật (tuỳ chọn): lưu vài trang bằng curl vào một thư mục với tên `home.html`, `forum.html`, `feed.html`, `thread.html`, rồi chạy:

```bash
VOZ_FIXTURES=/đường/dẫn/thư-mục ./gradlew testDebugUnitTest
```

## Cấu trúc

```
app/src/main/java/com/vozreader/app/
├── data/
│   ├── net/VozClient.kt        OkHttp + User-Agent của WebView, phát hiện Cloudflare
│   ├── net/CookieStore.kt      Kho cookie của OkHttp, chép qua lại với WebView lúc xác minh
│   ├── parser/VozParser.kt     HTML → box, thread, bài viết, kết quả tìm kiếm
│   ├── parser/ContentParser.kt nội dung bài (bbWrapper) → các block để vẽ bằng Compose
│   ├── repo/VozRepository.kt   URL và phân trang
│   ├── ai/                     Tóm tắt thread: nhà cung cấp, API key, gọi API
│   └── local/                  Room (bookmark), cài đặt
└── ui/
    ├── main/      màn chính + tab
    ├── feed/      bảng tin
    ├── forums/    danh sách box
    ├── forum/     thread trong box
    ├── thread/    đọc thread
    ├── search/    tìm kiếm
    ├── images/    xem ảnh
    ├── verify/    WebView vượt Cloudflare
    └── components/ card, nội dung bài, avatar...
```

## Build bản release

```bash
./gradlew assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

Bản release được ký bằng `keystore/voz-release.jks`, thông tin ký nằm trong `keystore.properties` (cả hai đã gitignore).

Khoá được cất trong một bucket R2 riêng tư. Máy mới chỉ cần đăng nhập đúng tài khoản Cloudflare rồi lấy về (cần Node.js):

```bash
npx wrangler login
scripts/signing-key.sh pull     # push: đưa khoá của máy này lên R2
```

Tài khoản đăng nhập có nhiều account thì đặt thêm `CLOUDFLARE_ACCOUNT_ID`. Không bao giờ mở công khai bucket này.
Phải sao lưu 2 file này: mất keystore thì không thể phát hành bản cập nhật đè lên bản đã cài.
Nếu không có `keystore.properties`, bản build sẽ ký tạm bằng debug key.
