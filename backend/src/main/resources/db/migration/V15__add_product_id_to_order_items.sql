ALTER TABLE order_items
    ADD COLUMN product_id UUID REFERENCES products(id) ON DELETE SET NULL;

-- Backfill product_id for existing order items through product_variants
UPDATE order_items oi
SET product_id = pv.product_id
FROM product_variants pv
WHERE oi.variant_id = pv.id
  AND oi.product_id IS NULL;

CREATE INDEX idx_order_items_product_id ON order_items(product_id);
