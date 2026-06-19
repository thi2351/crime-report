ALTER TABLE users ADD COLUMN full_name TEXT;
ALTER TABLE users ADD COLUMN phone_number TEXT;
ALTER TABLE users ADD COLUMN address TEXT;

UPDATE users
SET full_name = 'Nguyễn Văn Demo',
    phone_number = '0901234567',
    address = '123 Đường Demo, Q.Bình Thạnh, TP.HCM'
WHERE username = 'citizen.demo';
