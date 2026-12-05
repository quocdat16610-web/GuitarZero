# Guitar Zero

App học guitar từ số 0 bằng tiếng Việt.

- **Lộ trình 18 bài** từ nhạc lý đến solo blues. Mỗi bài có câu hỏi và thử thách đánh đàn: app nghe qua micro, đánh đúng nốt nào thì nốt đó sáng xanh.
- **Giọng giảng**: bấm “Nghe giảng bài” để app đọc bài cho bạn.
- **Hợp âm**: 18 thế bấm, chạm để nghe.
- **Gam**: ngũ cung, blues, trưởng, thứ ở mọi giọng.
- **Chép bài**: gửi video hoặc file nhạc, app chép ra bản hợp âm và tab, phát video kèm để nhìn và đánh theo (có phát chậm 0.5×, 0.75×).
- **Nghe**: lên dây, nhận nốt và hợp âm.
- **Điệu**: 22 điệu quạt và rải có đàn mẫu.

## Cài lên Android

1. Mở trang **Releases** của repo, tải file `GuitarZero.apk` mới nhất.
2. Mở file vừa tải. Nếu máy hỏi, cho phép “Cài ứng dụng không rõ nguồn gốc” cho trình duyệt.
3. Mở app, cho phép **micro** khi được hỏi.
4. Giọng giảng dùng giọng tiếng Việt của máy: *Cài đặt → Chuyển văn bản thành giọng nói → Google → tải Tiếng Việt* nếu máy chưa có.

## Dùng trên web

Bật GitHub Pages: *Settings → Pages → Deploy from a branch → `main` / `docs`*. App chạy ở `https://<tên-github>.github.io/guitar-zero/`, có micro trực tiếp và cài được lên màn hình chính.

## Cấu trúc

- `docs/` – toàn bộ app web (một file `index.html`, chạy không cần mạng).
- `android/` – dự án Android (Capacitor), sinh từ `docs/`.
- `.github/workflows/android.yml` – mỗi lần đẩy lên `main`, GitHub tự build APK và tạo Release.

Build tại máy (cần Node 24, JDK 21, Android SDK): `npm ci && npm run apk`.
