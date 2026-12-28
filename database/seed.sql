-- =====================================================================
-- Rental Management System - Sample Seed Data
-- Tai khoan mac dinh:
--   admin       / admin123   (ADMIN,  ACTIVE)
--   tenant_an   / tenant123  (TENANT, ACTIVE, tenant_id = 1)
--   tenant_binh / tenant123  (TENANT, LOCKED, tenant_id = 2)
-- Password hashes duoc sinh truc tiep tu server.security.PasswordUtil
-- =====================================================================

USE rental_management;

SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE notifications;
TRUNCATE TABLE payments;
TRUNCATE TABLE invoice_details;
TRUNCATE TABLE invoices;
TRUNCATE TABLE utility_readings;
TRUNCATE TABLE utility_meters;
TRUNCATE TABLE utility_rates;
TRUNCATE TABLE contracts;
TRUNCATE TABLE rooms;
TRUNCATE TABLE users;
TRUNCATE TABLE tenants;
SET FOREIGN_KEY_CHECKS = 1;

-- 1. Tenants
INSERT INTO tenants (tenant_id, full_name, national_id, phone, email, date_of_birth, address, status) VALUES
(1, 'Nguyen Van An',  '079200012345', '0909123456', 'an.nguyen@gmail.com',  '2002-05-14', 'Quan 1, TP.HCM',      'ACTIVE'),
(2, 'Tran Thi Binh',  '079301067890', '0912345678', 'binh.tran@gmail.com',  '2001-11-20', 'Thu Duc, TP.HCM',     'ACTIVE'),
(3, 'Le Hoang Cuong', '079199054321', '0987654321', 'cuong.le@gmail.com',   '1999-08-03', 'Binh Thanh, TP.HCM',  'INACTIVE');

-- 2. Users (DB-01: ADMIN -> tenant_id NULL; TENANT -> tenant_id NOT NULL)
INSERT INTO users (user_id, username, password_hash, role, tenant_id, status) VALUES
(1, 'admin',       'pbkdf2$65536$o/QRrrXlDc0MpuSfV6Qrnw==$AAyMHoK9pBoqBN3Y9JF7/w2IF+X4FFbkERs8sQfLq9o=', 'ADMIN',  NULL, 'ACTIVE'),
(2, 'tenant_an',   'pbkdf2$65536$yzg3CuqNeINxoWkyIqP9Cw==$YCnI3DFPk8xmIYqlgjmzqIB5GblGvhsBM0Tuun5CSEg=', 'TENANT', 1,    'ACTIVE'),
(3, 'tenant_binh', 'pbkdf2$65536$M8M29ZUE+vZJpnIIne6QFg==$4UMeW4II892qdDFgyXIhf6YKpSVOmktw5DY5TMVmoEA=', 'TENANT', 2,    'LOCKED');

-- 3. Rooms
INSERT INTO rooms (room_id, room_code, floor, area_m2, base_rent, max_occupants, status, description) VALUES
(1, 'P101', 1, 20.50, 3000000.00, 2, 'OCCUPIED',    'Phong co ban cong'),
(2, 'P102', 1, 18.00, 2700000.00, 2, 'AVAILABLE',   'Phong tang 1 gan cau thang'),
(3, 'P201', 2, 25.00, 3500000.00, 3, 'AVAILABLE',   'Phong rong, co gac xep'),
(4, 'P202', 2, 22.00, 3200000.00, 2, 'MAINTENANCE', 'Dang sua dieu hoa');

-- 4. Contracts
INSERT INTO contracts (contract_id, contract_code, room_id, tenant_id, start_date, end_date, monthly_rent, deposit_amount, payment_due_day, status, terms, created_by) VALUES
(1, 'HD-2026-001', 1, 1, '2026-01-01', '2026-12-31', 3000000.00, 3000000.00, 5, 'ACTIVE', 'Thanh toan tien phong truoc ngay 5 hang thang.', 1),
(2, 'HD-2026-002', 2, 2, '2026-06-01', '2027-05-31', 2700000.00, 2700000.00, 5, 'DRAFT',  'Hop dong nhap cho xac nhan.', 1);

-- 5. Utility Rates
INSERT INTO utility_rates (rate_id, utility_type, unit, price_per_unit, effective_from, created_by) VALUES
(1, 'ELECTRICITY', 'kWh',  3500.00, '2026-01-01', 1),
(2, 'WATER',       'm3',  18000.00, '2026-01-01', 1);

-- 6. Utility Meters
INSERT INTO utility_meters (meter_id, room_id, utility_type, meter_number, installed_at, removed_at, status) VALUES
(1, 1, 'ELECTRICITY', 'EL-P101-01', '2025-12-01', NULL, 'ACTIVE'),
(2, 1, 'WATER',       'WT-P101-01', '2025-12-01', NULL, 'ACTIVE');

-- 7. Utility Readings
INSERT INTO utility_readings (reading_id, meter_id, contract_id, rate_id, billing_month, reading_date, previous_reading, current_reading, consumption, unit_price, amount, recorded_by) VALUES
(1, 1, 1, 1, '2026-11-01', '2026-11-30', 120.00, 205.50, 85.50,  3500.00, 299250.00, 1),
(2, 2, 1, 2, '2026-11-01', '2026-11-30',  30.00,  38.00,  8.00, 18000.00, 144000.00, 1);

-- 8. Invoices
INSERT INTO invoices (invoice_id, invoice_code, contract_id, billing_month, issued_date, due_date, total_amount, status, notes, created_by) VALUES
(1, 'INV-202611-001', 1, '2026-11-01', '2026-12-01', '2026-12-05', 3593250.00, 'PARTIALLY_PAID', 'Hoa don ky thang 11',      1),
(2, 'INV-202612-001', 1, '2026-12-01', '2026-12-28', '2027-01-05', 3150000.00, 'DRAFT',          'Hoa don nhap ky thang 12', 1);

-- 9. Invoice Details
INSERT INTO invoice_details (invoice_id, item_type, description, quantity, unit, unit_price, line_total, reading_id) VALUES
(1, 'RENT',        'Tien phong thang 11/2026', 1.00,  'thang', 3000000.00, 3000000.00, NULL),
(1, 'ELECTRICITY', 'Tien dien (85.5 kWh)',     85.50, 'kWh',      3500.00,  299250.00, 1),
(1, 'WATER',       'Tien nuoc (8 m3)',          8.00, 'm3',      18000.00,  144000.00, 2),
(1, 'SERVICE',     'Rac + Internet',            1.00, 'thang',  150000.00,  150000.00, NULL),
(2, 'RENT',        'Tien phong thang 12/2026', 1.00,  'thang', 3000000.00, 3000000.00, NULL),
(2, 'SERVICE',     'Rac + Internet',            1.00, 'thang',  150000.00,  150000.00, NULL);

-- 10. Payments
INSERT INTO payments (payment_id, payment_code, invoice_id, amount, payment_method, transaction_reference, payment_date, status, received_by, note) VALUES
(1, 'PAY-202612-001', 1, 1000000.00, 'BANK_TRANSFER', 'VCB99887766', '2026-12-03 10:15:00', 'COMPLETED', 1, 'Thanh toan dot 1');

-- 11. Notifications
INSERT INTO notifications (notification_id, user_id, invoice_id, notification_type, title, content, scheduled_at, sent_at, read_at, status) VALUES
(1, 2, 1, 'INVOICE_ISSUED',  'Hoa don ky thang 11/2026 da phat hanh', 'Vui long thanh toan hoa don INV-202611-001 truoc ngay 2026-12-05.', '2026-12-01 08:00:00', '2026-12-01 08:00:00', NULL, 'SENT'),
(2, 2, 1, 'PAYMENT_OVERDUE', 'Nhac han hoa don INV-202611-001',       'Hoa don cua ban con du no chua thanh toan du. Vui long kiem tra lai.', '2026-12-06 08:00:00', '2026-12-06 08:00:00', NULL, 'SENT');
