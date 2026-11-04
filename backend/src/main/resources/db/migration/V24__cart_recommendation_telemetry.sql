ALTER TABLE recommendation_telemetry ALTER COLUMN placement TYPE VARCHAR(32);
ALTER TABLE recommendation_telemetry DROP CONSTRAINT recommendation_telemetry_placement_check;
ALTER TABLE recommendation_telemetry ADD CONSTRAINT recommendation_telemetry_placement_check
    CHECK (placement IN ('HOME','PDP','ADD_TO_CART','CART','CART_BESTSELLER'));
ALTER TABLE recommendation_telemetry DROP CONSTRAINT recommendation_telemetry_pool_source_check;
ALTER TABLE recommendation_telemetry ADD CONSTRAINT recommendation_telemetry_pool_source_check
    CHECK (pool_source IN ('PERSONALIZED','TRENDING','CATALOG_FALLBACK','BESTSELLER'));
ALTER TABLE recommendation_telemetry DROP CONSTRAINT recommendation_telemetry_item_origin_check;
ALTER TABLE recommendation_telemetry ADD CONSTRAINT recommendation_telemetry_item_origin_check
    CHECK (item_origin IN ('POOL','CONTEXT_AUGMENTATION','SALES_RANKING'));
