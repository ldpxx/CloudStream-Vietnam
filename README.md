# CloudStream Vietnam

Kho thử nghiệm Extension cho CloudStream, sử dụng nguồn nội dung được phép phát. Không chứa file phim.

## Trạng thái
- OpenMediaDemo: mẫu kiểm thử phát video có giấy phép CC BY 3.0.
- MotChilly: chưa tích hợp; chưa thể kiểm tra nguồn do quyền truy cập bị từ chối. Chưa có xác minh quyền phân phối.

## Cài đặt (sau khi workflow Build thành công)
Thêm kho trong CloudStream bằng URL:
https://raw.githubusercontent.com/ldpxx/CloudStream-Vietnam/main/repo.json

## Build
JDK 17, Android SDK 35, Gradle 8.12. Chạy `gradle make makePluginsJson`. GitHub Actions phát hành các bản build thành công lên nhánh builds; không sử dụng Antigravity. Không xem trạng thái demo là kết quả kiểm thử trên TV.

## Nguồn mẫu
Big Buck Bunny (2008), Blender Foundation / Blender Institute, CC BY 3.0. https://creativecommons.org/licenses/by/3.0/ ; https://creativecommons.org/2008/06/13/big-buck-bunny-beautiful-cc-licensed-3d-short/ . Video từ máy chủ mirror MIT/Kodi, không sửa đổi.
