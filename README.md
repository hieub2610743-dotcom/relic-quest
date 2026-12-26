# Medieval Notice Board Quests (Fabric 1.20.1)

Mod Minecraft **1.20.1** (Fabric Loader `0.20.1`, Fabric API `0.92.2+1.20.1`) sử dụng trực tiếp model 3D `notice_board.bbmodel` (57 khối, texture `256x256`) và 4 tờ giấy nhiệm vụ RPG trung cổ.

## Tính năng
- **Model 3D Blockbench gốc** render bằng `BlockEntityRenderer` (không cần GeckoLib), tự phát sáng 2 lõi đèn lồng vào ban đêm.
- **Multi-block 3×2**: click trực tiếp từng tờ giấy dán trên bảng để mở chi tiết nhiệm vụ (`QuestDetailScreen`), click khung gỗ để mở tổng quan bảng (`QuestBoardScreen`).
- **Dán ngẫu nhiên 1–3 tờ nhiệm vụ** (cho phép trùng loại), reset sau **24 giờ thực** (lưu NBT).
- **Hệ thống 5 hạng `D < C < B < A < S`**: kích hoạt **D, C, B** (27 nhiệm vụ Săn Quái / Thu Thập / Giải Đố) và **62 nhiệm vụ Relic hạng A** (42 món `relics_rpgs` không craft được + 20 trang sức unique `jewelry`; đã loại 6 tượng `jewel_figurine_*` craft được và 4 ID chỉ có trong lang). `a_rank.json` và `s_rank.json` để trống sẵn chờ bổ sung.
- **5 cơ chế giải đố khác nhau**: Trắc nghiệm A/B/C/D, Mật mã số/logic, Mật mã Caesar động theo seed, Dâng vật phẩm ẩn theo thơ, Khám phá Biome manh mối, và Chuỗi 3 câu hỏi Học giả.
- **Tích hợp tiền xu (`smp_currency`)**: trả thưởng bằng **Xu Đồng / Xu Bạc / Xu Vàng** (`smp_currency:copper_coin`, `silver_coin`, `gold_coin`, giữ nguyên XP) — hạng **D**: 5–9đ, **C**: 9–13đ, **B**: 13–17đ, **A**: 1 Vàng + 0–5 Bạc (roll cố định theo từng tờ nhiệm vụ, lưu NBT).
- **UI RPG Fantasy Medieval**: khung gỗ sồi nẹp đồng đinh tán, giấy da cổ, huy hiệu hạng màu kim loại/ngọc, icon xu đồng thưởng kèm tooltip và đồng hồ đếm ngược 24H trực tiếp.

## Cách build trên GitHub Actions
1. Giải nén file ZIP và push toàn bộ nội dung lên repository GitHub mới (nhánh `main`).
2. Vào tab **Actions** → chọn **Build Fabric Mod** → nhấn **Run workflow** (hoặc tự build khi push).
3. Tải artifact **`notice-board-quests-1.20.1`** (`.jar`) bỏ vào thư mục `mods/` (cần cài kèm **Fabric API** cho MC 1.20.1 và **SMP Currency** `smp_currency`).

> **Lưu ý `loader_version`**: Trong `gradle.properties` đang đặt `loader_version=0.20.1` đúng theo yêu cầu. Nếu Fabric Maven báo không tìm thấy bản `0.20.1`, chỉ cần sửa dòng đó sang bản Fabric Loader hợp lệ trên Maven (ví dụ `0.16.10`) rồi chạy lại workflow. `fabric.mod.json` dùng `>=0.15.0` nên JAR vẫn tương thích bình thường.

## Công thức chế tạo (Crafting Table)
```
[Iron Ingot] [Oak Planks] [Iron Ingot]
[Paper]      [Paper]      [Paper]
[Lantern]    [Oak Planks] [Lantern]
```
Hoặc lấy trong Creative tab **Functional Blocks** / lệnh `/give @s noticeboardquests:notice_board`.

## Lệnh tiện ích
- `/questboard log` — xem tiến độ các nhiệm vụ đang nhận.
- `/questboard check` — kiểm tra ngay điều kiện nhiệm vụ tìm vùng đất (biome).
- `/questboard info` — xem số tờ dán và thời gian đếm ngược reset của bảng đang nhìn.
- `/questboard reset` *(OP)* — reset và roll lại ngay nhiệm vụ trên bảng đang nhìn.

## Bật hạng A, S và Relic khi cập nhật
Thêm nhiệm vụ vào `a_rank.json`, `s_rank.json`, `relic.json` trong `src/main/resources/data/noticeboardquests/quests/` rồi chỉnh `config/noticeboardquests.json` (tự sinh khi chạy game lần đầu):
```json
{
  "resetHours": 24,
  "minQuests": 1,
  "maxQuests": 3,
  "allowDuplicateCategory": true,
  "categoryWeights": { "SLAY": 35, "GATHER": 35, "RIDDLE": 30, "RELIC": 4 },
  "rankWeights": { "D": 40, "C": 28, "B": 17, "A": 10, "S": 5 }
}
```
