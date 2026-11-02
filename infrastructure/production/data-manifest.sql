-- Run on source BEFORE export and target AFTER restore, while app writers are stopped.
-- Counts/metadata only: no customer details, password hashes or tokens in the output.
BEGIN TRANSACTION ISOLATION LEVEL REPEATABLE READ READ ONLY;
SELECT tablename,
       (xpath('//row/n/text()', query_to_xml(
           format('SELECT count(*) AS n FROM public.%I', tablename),
           false, false, '')))[1]::text AS row_count
FROM pg_tables
WHERE schemaname = 'public'
ORDER BY tablename;

SELECT version, description, checksum, success
FROM flyway_schema_history ORDER BY installed_rank;

SELECT count(*) AS variants_without_inventory
FROM product_variants v LEFT JOIN inventory i ON i.variant_id = v.id
WHERE i.id IS NULL;
COMMIT;
