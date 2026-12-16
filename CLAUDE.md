# T-C- TonTon (Thu Chi Gia Đình) — ghi nhớ dự án cho Claude

Đọc file này đầu tiên ở bất kỳ máy / phiên làm việc nào. Mọi thứ cần thiết để làm tiếp đều nằm trong kho này; không cần hỏi lại người dùng những điều đã ghi ở đây.

## Cách làm việc giữa nhiều máy (Windows, Macbook, đám mây)
- Người dùng chỉ bật **một máy mỗi lần**. Nguồn sự thật duy nhất là GitHub: `shjnhyewoo/thu-chi-gia-dinh` (nhánh `main`).
- **Bắt đầu phiên:** chạy `git pull --ff-only` trước khi sửa. Nếu máy kia đã đẩy thay đổi, phải kéo về rồi mới làm.
- **Kết thúc phiên:** commit, và đẩy lên khi người dùng đồng ý (xem mục Phát hành). Không để việc dở chỉ nằm trên một máy.
- Lịch sử trò chuyện và bộ nhớ của Claude **không** đồng bộ giữa các máy. Vì vậy mọi quyết định quan trọng phải được ghi vào file này hoặc vào commit.
- Kho này là công khai: **không** đưa vào đây dữ liệu tài chính cá nhân, file sao lưu CSV, email, mật khẩu hay khóa ký.

## Phát hành (quan trọng)
- Đẩy lên `main` mà có đổi `index.html`, `android/**` hoặc `.github/workflows/android.yml` sẽ **tự build APK và phát hành bản mới** (GitHub Actions). Nên **luôn hỏi người dùng trước khi đẩy** những thay đổi này. Đổi file chỉ có tài liệu (như file này) thì không kích hoạt build.
- Số bản tính từ số lần chạy workflow (`run_number`), quy tắc nằm trong `.github/workflows/android.yml`: 2.0.x (16–21), 2.1.x (22–27), 3.0.x (28–34), 3.1.x (35–40), 3.2.x (41–50), từ lần 51 là 3.3.x (số thứ tự = run_number − 16, xem workflow). Thẻ phát hành dạng `v3.1.0`.
- APK ký bằng khóa cố định lưu trong GitHub Secrets (`KEYSTORE_B64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`) để cài đè không mất dữ liệu. Không tạo khóa mới. Bản gốc của khóa nằm ở thư mục `~/.thuchi-keystore` trên Macbook; người dùng cần tự sao lưu.
- Ghi chú phát hành lấy từ dòng đầu của tên commit, và hiện trong bảng cập nhật của app: viết tên commit bằng tiếng Việt, ngắn gọn, nói rõ app đổi gì.

## Cấu trúc
- `index.html`: toàn bộ app (HTML + CSS + JS trong một file, không thư viện). Dữ liệu lưu `localStorage` khóa `thuchi-giadinh-v1`.
- `android/`: vỏ WebView (`MainActivity.java`) nạp `index.html` từ assets. Cầu nối `AndroidBridge`: `saveFile`, `version`, `checkUpdate`, `installUpdate`. Workflow chép `index.html` vào assets khi build.
- Cập nhật trong app: Khác → Cập nhật ứng dụng. Hỏi GitHub Releases, tải APK, mở trình cài của Android (Android luôn bắt người dùng tự bấm Cài đặt).
- Trang web chạy được trực tiếp tại GitHub Pages: https://shjnhyewoo.github.io/thu-chi-gia-dinh/

## Giao diện và yêu cầu của người dùng (đã chốt)
- Giao diện tiếng Việt, theo app mẫu **Kakeibo**: thanh dưới có **4 tab** (Nhập vào, Lịch, Báo cáo, Khác). Đã **bỏ tab Ngân sách**; dữ liệu ngân sách cũ vẫn giữ trong dữ liệu / sao lưu.
- **Không viết tắt số tiền** (không 15tr, 900k): luôn hiện đủ, dấu chấm phân cách nghìn. Các số tiền in **đậm**.
- App dùng cá nhân: **đã bỏ mục Người / Thành viên**. Trường `who` cũ giữ trong dữ liệu nhưng không hiển thị.
- Ngày không có giao dịch hiện **0** trên Lịch (chỉ hiển thị, không tạo giao dịch).
- Báo cáo danh mục trong năm: chạm vào danh mục chỉ hiện **theo tháng** (12 dòng có thanh ngang), chạm tháng để xem các khoản.
- Chi phí cố định giống Kakeibo: tiêu đề, số tiền, danh mục, lặp lại, bắt đầu, kết thúc, "vào thứ bảy và chủ nhật". Danh sách hiện đủ mọi khoản (đang chạy trước, đã kết thúc sau). Có ngày kết thúc thì ghi sẵn mọi tháng đến ngày đó; không có thì ghi dần đến hôm nay.

## Đồng bộ dữ liệu với app Kakeibo (CSV)
- Nhập: Khác → Khôi phục / nhập từ file CSV, nhận file sao lưu Kakeibo (`#DAILY_DATAS`, `#CATEGORIES`, `#FIXED_COST_SETTINGS`, `#ACCOUNT_BOOKINGS`). Danh mục bị thay bằng danh mục của file; nhập lại cùng file không bị nhân đôi.
- Xuất: Khác → Xuất sang app Kakeibo (CSV), đúng định dạng gốc (LF, không BOM, mã danh mục / khoản định kỳ giữ nguyên). Nhập file thật rồi xuất ra phải khớp 100% từng dòng; đây là phép thử chuẩn khi sửa phần này.
- Các dòng số tiền 0 của Kakeibo được giữ và ghi trả khi xuất.
- Chưa kiểm chứng: mã của tùy chọn "vào thứ bảy và chủ nhật" ngoài "Không làm gì" (đang giả định 1 = lùi về thứ sáu, 2 = dời sang thứ hai) và việc app Kakeibo thật có chấp nhận file xuất ra hay không.

## Cách thử khi sửa
- Chạy `python3 -m http.server` trong một thư mục tạm có chép `index.html`, mở bằng trình duyệt khung điện thoại 375x812. Thử nhập file Kakeibo thật, các tab, và kiểm tra không có lỗi JS.
- Dọn sạch dữ liệu thử (localStorage, file CSV tạm) sau khi xong, vì đó là dữ liệu tài chính cá nhân.
- Phần Android chỉ kiểm tra được qua CI (build thành công); việc cài thật phải do người dùng thử trên điện thoại.
