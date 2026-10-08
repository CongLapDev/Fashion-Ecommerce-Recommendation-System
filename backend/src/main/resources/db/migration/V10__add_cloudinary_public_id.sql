ALTER TABLE product_images
    ADD COLUMN cloudinary_public_id VARCHAR(255);

CREATE UNIQUE INDEX uk_product_images_cloudinary_public_id
    ON product_images(cloudinary_public_id)
    WHERE cloudinary_public_id IS NOT NULL;
