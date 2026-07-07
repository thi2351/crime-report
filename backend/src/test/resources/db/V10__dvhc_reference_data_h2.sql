CREATE TABLE IF NOT EXISTS provinces (
    id          INTEGER PRIMARY KEY,
    name        VARCHAR(255),
    name_slug   VARCHAR(255),
    full_name   VARCHAR(255),
    type        VARCHAR(50)
);

CREATE TABLE IF NOT EXISTS wards (
    id               INTEGER PRIMARY KEY,
    province_id      INTEGER NOT NULL,
    name             VARCHAR(255),
    slug             VARCHAR(255),
    type             VARCHAR(50),
    name_with_type   VARCHAR(255),
    path             VARCHAR(255),
    path_with_type   VARCHAR(255)
);

MERGE INTO provinces (id, name, name_slug, full_name, type) KEY (id) VALUES
(11, 'Hà Nội', 'ha-noi', 'Thành phố Hà Nội', 'thanh-pho'),
(12, 'Hồ Chí Minh', 'ho-chi-minh', 'Thành phố Hồ Chí Minh', 'thanh-pho');

MERGE INTO wards (id, province_id, name, slug, type, name_with_type, path, path_with_type) KEY (id) VALUES
(7948, 12, 'Bến Thành', 'ben-thanh', 'phuong', 'Phường Bến Thành', 'Bến Thành, Hồ Chí Minh', 'Phường Bến Thành, Thành phố Hồ Chí Minh'),
(524, 12, 'Xóm Chiếu', 'xom-chieu', 'phuong', 'Phường Xóm Chiếu', 'Xóm Chiếu, Hồ Chí Minh', 'Phường Xóm Chiếu, Thành phố Hồ Chí Minh'),
(267, 11, 'Minh Châu', 'minh-chau', 'xa', 'Xã Minh Châu', 'Minh Châu, Hà Nội', 'Xã Minh Châu, Thành phố Hà Nội');
