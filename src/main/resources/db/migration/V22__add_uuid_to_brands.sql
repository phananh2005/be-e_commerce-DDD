ALTER TABLE brands ADD COLUMN uuid BINARY(16);
UPDATE brands SET uuid = UUID_TO_BIN(UUID());
ALTER TABLE brands MODIFY COLUMN uuid BINARY(16) NOT NULL, ADD CONSTRAINT uk_brands_uuid UNIQUE (uuid);

-- Banner đang trỏ tới thương hiệu theo id cũ.
UPDATE banners b
    JOIN brands br ON b.link_url = CONCAT('/?brandId=', br.id)
SET b.link_url = CONCAT('/?brandUuid=', BIN_TO_UUID(br.uuid));
