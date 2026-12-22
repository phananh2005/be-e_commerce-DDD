ALTER TABLE categories ADD COLUMN uuid BINARY(16);
UPDATE categories SET uuid = UUID_TO_BIN(UUID());
ALTER TABLE categories MODIFY COLUMN uuid BINARY(16) NOT NULL, ADD CONSTRAINT uk_categories_uuid UNIQUE (uuid);

-- Banner đang trỏ tới danh mục theo id cũ.
UPDATE banners b
    JOIN categories c ON b.link_url = CONCAT('/?categoryId=', c.id)
SET b.link_url = CONCAT('/?categoryUuid=', BIN_TO_UUID(c.uuid));
