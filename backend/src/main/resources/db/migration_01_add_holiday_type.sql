-- ============================================================================
-- Migration 01: Phân loại ngày lễ Nhật Bản (NATIONAL) & ngày nghỉ công ty (COMPANY)
-- Áp dụng cho: attendance_db (MySQL 8.x Local)
-- Cách chạy: mở file này trong MySQL Workbench / DBeaver và nhấn Execute (⚡)
-- ============================================================================

USE attendance_db;

-- 1. Thêm cột holiday_type vào bảng holidays (mặc định 'NATIONAL' cho ngày lễ Nhật)
ALTER TABLE holidays
    ADD COLUMN holiday_type VARCHAR(20) NOT NULL DEFAULT 'NATIONAL'
    COMMENT 'NATIONAL: 祝日 (Ngày lễ Nhật) | COMPANY: 会社休日 (Ngày nghỉ công ty)'
    AFTER holiday_name;

-- 2. Phân loại lại các ngày nghỉ công ty hiện có trong dữ liệu mẫu (nếu có)
-- (Có thêm holiday_id > 0 để chạy được ngay cả khi bật Safe Update Mode trong MySQL Workbench)
UPDATE holidays
SET holiday_type = 'COMPANY'
WHERE holiday_id > 0
  AND (
    holiday_name LIKE '%年末年始%'
    OR holiday_name LIKE '%元日%'
  );

-- 3. (Tham khảo) Mẫu câu lệnh Admin nạp lịch nghỉ năm sau vào tháng 12:
-- INSERT INTO holidays (holiday_name, holiday_type, holiday_date) VALUES
--   ('元日', 'NATIONAL', '2027-01-01'),
--   ('成人の日', 'NATIONAL', '2027-01-11'),
--   ('年末年始休暇', 'COMPANY', '2027-12-30'),
--   ('年末年始休暇', 'COMPANY', '2027-12-31');
