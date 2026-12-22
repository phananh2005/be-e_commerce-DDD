-- Banner và logo demo trước đây nằm trong thư mục public của frontend, nay lưu trên Cloudinary.
UPDATE banners
SET image_url = CONCAT('https://res.cloudinary.com/dc3gsivt6/image/upload/banner/demo-', SUBSTRING_INDEX(image_url, '/', -1))
WHERE image_url LIKE '/banners/%';

UPDATE brands
SET image_url = CONCAT('https://res.cloudinary.com/dc3gsivt6/image/upload/brand/demo-', SUBSTRING_INDEX(image_url, '/', -1))
WHERE image_url LIKE '/brands/%';
