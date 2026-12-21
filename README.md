# CloudStream Vietnam

Kho thử nghiệm Extension cho CloudStream, sử dụng nguồn nội dung được phép phát. Không chứa file phim.

## Trạng thái
- OpenMediaDemo: mẫu kiểm thử phát video có giấy phép CC BY 3.0.
- MotChilly (beta): danh mục, tìm kiếm, metadata và tập phim theo HTML đã quan sát. Hỗ trợ nguồn HTTPS MP4/HLS công khai hoặc extractor tích hợp sẵn của CloudStream; server nhúng chưa được đảm bảo tương thích. Chỉ dùng cho nội dung có quyền tích hợp; không vượt xác thực, DRM hoặc bảo vệ truy cập.

## Cài đặt (sau khi workflow Build thành công)
Thêm kho trong CloudStream bằng URL:
https://raw.githubusercontent.com/ldpxx/CloudStream-Vietnam/main/repo.json

## Build
JDK 17, Android SDK 35, Gradle 8.12. Chạy `gradle make makePluginsJson`. GitHub Actions phát hành các bản build thành công lên nhánh builds; không sử dụng Antigravity. Không xem trạng thái demo là kết quả kiểm thử trên TV.

## Nguồn mẫu
Big Buck Bunny (2008), Blender Foundation / Blender Institute, CC BY 3.0. https://creativecommons.org/licenses/by/3.0/ ; https://creativecommons.org/2008/06/13/big-buck-bunny-beautiful-cc-licensed-3d-short/ . Video từ máy chủ mirror MIT/Kodi, không sửa đổi.
