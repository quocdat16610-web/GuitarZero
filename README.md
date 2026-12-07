# Guitar Zero

App học guitar từ số 0 bằng tiếng Việt.

- **Lộ trình 18 bài** từ nhạc lý đến solo blues. Mỗi bài có câu hỏi và thử thách đánh đàn: app nghe qua micro, đánh đúng nốt nào thì nốt đó sáng xanh.
- **Giọng giảng**: bấm “Nghe giảng bài” để app đọc bài cho bạn.
- **Hợp âm**: 18 thế bấm, chạm để nghe.
- **Gam**: ngũ cung, blues, trưởng, thứ ở mọi giọng.
- **Tự cập nhật** (bản Android): khi có mạng, app tự tải giao diện mới nhất từ repo này, lần mở sau là dùng bản mới, không cần cài lại APK. Bản mới bị lỗi thì sau 3 lần mở app tự quay về bản cũ. Chỉ khi đổi phần native (quyền, plugin) mới cần cài APK mới.
  - Khi phát hành: tăng `GZ_VER` (dạng yyyymmddNN) ở đầu `docs/index.html`.
- **Lộ trình 21 bài**, mỗi bài có phần giảng chi tiết: hiểu kỹ hơn, làm từng bước, lỗi hay gặp, kế hoạch tập, nút nghe ví dụ. Có bài tư thế cầm đàn, đổi hợp âm và tay phải (quạt chả, móc dây).
- **Video hoạt hình**: 9 video 2D vẽ trực tiếp trong app (dây đàn, lên dây đàn với khóa đàn xoay và máy lên dây, Em và Am, điệu Ballad, móc dây P i m a, hợp âm chặn F, đổi hợp âm bằng ngón neo, nửa cung, solo ngũ cung La thứ với gảy luân phiên, câu lick và kỹ thuật bend), vẽ bàn tay thật (ngón, đốt, móng, ngón trỏ chặn, tay phải cầm pick và móc dây), có giọng giảng, phụ đề, tiếng đàn khớp hình, tua theo cảnh. Xem ở trang Lộ trình và ngay trong bài học tương ứng.
- **Bài hát theo tiến độ**: 30 bài tiếng Việt và tiếng Anh, hợp âm lấy từ Hợp Âm Chuẩn. Bài được xếp theo những hợp âm bạn đã học: bài đánh được ngay lên đầu, bài còn thiếu thì ghi rõ cần học bài nào. Chọn một đoạn hoặc cả bài để chơi như trò chơi, có nút tìm video hướng dẫn trên YouTube. Trong app Android, ô **Tìm bài bất kỳ** tự tìm trên Hợp Âm Chuẩn và lấy hợp âm về. Lời bài hát được lấy trực tiếp lúc mở bài và chạy theo hợp âm ngay trong trò chơi; lời không nằm trong mã nguồn. Trên bản web thì dán bản hợp âm vào. Ở chế độ Chấm điểm có **Tự chỉnh tốc độ**: bấm hụt nhiều thì bài và video ca sĩ tự chậm lại (75%, 50%), đánh đúng đều thì nhanh dần lên lại. Có 3 kiểu đệm: Quạt dễ, Quạt theo điệu (↓ ↑ theo điệu của bài) và Rải (móc dây P i m a). **Giọng ca sĩ**: app tìm video của bài trên YouTube (hoặc bạn dán link) và phát bằng trình phát chính thức của YouTube. Lần đầu bấm **Xem mẫu**, ca sĩ hát, app vừa nghe vừa tự bắt nhịp, đàn mẫu đệm theo ngay, hợp âm và lời chạy theo ca sĩ. Từ lần sau, trò chơi tự chạy khớp với ca sĩ để bạn đệm. Ngoài ra có **🤖 Tự khớp**: điện thoại phát video ra loa, app nghe qua micro, nhận ra hợp âm rồi dò theo thứ tự trong bản hợp âm để tìm chỗ đổi. Hoặc chọn ✋ Khớp bằng tay. Chỉ cần làm một lần cho mỗi bài. Sau đó Xem mẫu và Chấm điểm chạy theo đúng video.
- **Lưu tiến trình**: app tự lưu vào bộ nhớ riêng và vào file Documents/GuitarZero/guitarzero-backup.json. Sao lưu và khôi phục được bằng mã hoặc bằng file.
- **Cập nhật không xung đột**: APK được ký bằng một khóa cố định, lấy từ secret `GZ_KEYSTORE_B64` của repo, và số phiên bản tăng theo mỗi lần build. Nhờ vậy bản mới cài đè lên bản cũ mà không mất dữ liệu.
- **Chơi theo**: nốt và hợp âm chạy trên 6 làn dây tới vạch, app nghe qua micro và chấm Hoàn hảo, Tốt, Trượt. Có chế độ Chờ tôi, Xem mẫu, tốc độ 50–100%, sao và kỷ lục. 10 bài tập (dây buông, hợp âm, giai điệu dân gian, ngũ cung, boogie) và chơi theo được mọi bài đã chép từ video.
- **Luyện mỗi ngày**: chuỗi ngày tập và mục tiêu phút mỗi ngày (chỉ tính lúc đang tập thật); trò Đổi hợp âm 1 phút chấm qua micro; Nhớ nốt trên cần đàn; Luyện tai (trưởng/thứ, quãng, dây buông); Tìm tên hợp âm từ thế bấm.
- **Chép bài**: gửi video hoặc file nhạc, app chép ra bản hợp âm và tab, phát video kèm để nhìn và đánh theo (có phát chậm 0.5×, 0.75×).
  - Dùng được với video hướng dẫn: tự bỏ qua lời giảng và tiếng hát, tự bù khi đàn trong video lên dây lệch.
  - Tay phải: đoán kiểu quạt (X = xuống, L = lên) và tốc độ BPM, so với thư viện điệu, bấm một nút để tập điệu đó.
  - Lời bài hát: dán lời, chạm theo video để đồng bộ, hợp âm hiện trên đúng chữ (kiểu [Am]lời).
  - Capo, gợi ý capo, sửa hợp âm sai, xoá nốt thừa; hợp âm app chưa chắc có viền đứt.
- **Chấm chi tiết** (Chơi theo và bài hát): app bắt đúng khoảnh khắc bạn gảy (chính xác đến vài phần nghìn giây, không làm tròn theo khung 50 ms), biết dây nào trong hợp âm không kêu, dây trầm nào bị quạt thừa, và đàn đang lệch bao nhiêu cent. Cuối mỗi lượt có 4 thang điểm (Đúng nốt, Đúng lúc, Đều tay, Tiếng sạch) và 1–2 gợi ý sửa cụ thể, kèm nút mở Lên dây hoặc trò Đổi hợp âm đúng cặp bạn đổi chậm. Nút **⏱ Đo độ trễ** phát 8 tiếng click và đo độ trễ loa → micro của máy để chấm Đúng lúc chuẩn hơn.
- **Bộ nghe native + AI** (APK từ bản này): trong app Android, micro được đọc trực tiếp bằng AudioRecord (nguồn âm thô nếu máy hỗ trợ), xử lý bằng Java mỗi 5 ms, nên tiếng gảy được đánh dấu theo đúng thời điểm âm thanh tới micro. Model **Basic Pitch** (Spotify, Apache-2.0; `android/app/src/main/assets/nmp.tflite` được dựng lại từ trọng số gốc cho đầu vào 1,5 giây để chạy nhanh hơn) chạy ngay trên máy 4 lần mỗi giây để nghe từng nốt trong hợp âm, kể cả dây trầm. Bật/tắt bằng ô “🤖 AI nhận hợp âm” trong Chơi theo. Máy không có plugin (bản web, APK cũ) tự dùng bộ nghe web như trước.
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

- `android/app/src/main/java/vn/guitarzero/app/audio/` – bộ nghe native: `GzDsp` (tiếng gảy, cao độ, phổ; Java thuần, chạy thử được trên máy tính), `GzResample`, `GzPitchModel` (Basic Pitch qua LiteRT), `GzAudioPlugin` (plugin Capacitor).

- `docs/` – toàn bộ app web (một file `index.html`, chạy không cần mạng).
- `android/` – dự án Android (Capacitor), sinh từ `docs/`.
- `.github/workflows/android.yml` – mỗi lần đẩy lên `main`, GitHub tự build APK và tạo Release.

Build tại máy (cần Node 24, JDK 21, Android SDK): `npm ci && npm run apk`.
