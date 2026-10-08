INSERT INTO inventory (variant_id, quantity, reserved_quantity, reorder_threshold)
SELECT variant.id, 0, 0, 5
FROM product_variants variant
WHERE NOT EXISTS (SELECT 1 FROM inventory stock WHERE stock.variant_id = variant.id);

CREATE OR REPLACE FUNCTION create_default_inventory_for_variant()
RETURNS TRIGGER AS $$
BEGIN
    INSERT INTO inventory (variant_id, quantity, reserved_quantity, reorder_threshold)
    VALUES (NEW.id, 0, 0, 5)
    ON CONFLICT (variant_id) DO NOTHING;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_product_variant_default_inventory
AFTER INSERT ON product_variants
FOR EACH ROW EXECUTE FUNCTION create_default_inventory_for_variant();
