ALTER TABLE orders ADD COLUMN paid_at TIMESTAMPTZ;
ALTER TABLE order_items ADD COLUMN category_id_snapshot UUID;
ALTER TABLE order_items ADD COLUMN category_name_snapshot VARCHAR(150);
ALTER TABLE order_items ADD COLUMN net_amount_snapshot DECIMAL(12,2) CHECK (net_amount_snapshot >= 0);

CREATE INDEX idx_order_history_reporting ON order_status_history(order_id, status, created_at);
CREATE INDEX idx_returns_reporting ON order_returns(decided_at, order_id) WHERE status='APPROVED';
CREATE INDEX idx_orders_cod_pending ON orders(ordered_at, id) WHERE payment_method='COD' AND status='PENDING';

-- Order owns these projections. No current product/category lookup is used for history.
CREATE VIEW order_reporting_facts AS
WITH history AS (
    SELECT order_id,
           min(created_at) FILTER (WHERE status='DELIVERED') AS delivered_at,
           min(created_at) FILTER (WHERE note='ZaloPay payment confirmed') AS confirmed_paid_at,
           min(created_at) FILTER (WHERE status='CANCELLED') AS cancelled_at
    FROM order_status_history GROUP BY order_id
), facts AS (
    SELECT o.*, h.delivered_at, h.cancelled_at,
           coalesce(o.paid_at,h.confirmed_paid_at,
               CASE WHEN o.payment_method='COD' AND o.payment_status IN ('PAID','REFUNDED') THEN h.delivered_at END) AS paid_evidence_at
    FROM orders o LEFT JOIN history h ON h.order_id=o.id
)
SELECT facts.*,
       CASE WHEN delivered_at IS NOT NULL AND paid_evidence_at IS NOT NULL
                 AND payment_status IN ('PAID','REFUNDED')
            THEN greatest(delivered_at,paid_evidence_at) END AS recognized_at,
       subtotal-discount_amount AS merchandise_amount
FROM facts;

-- Legacy allocation is derived only from immutable line/header monetary snapshots.
-- Truncate to cents, then distribute one cent to fractional lines in UUID order.
CREATE VIEW order_reporting_lines AS
WITH weights AS (
    SELECT i.*, sum(subtotal) OVER (PARTITION BY order_id) AS line_total,
           sum(net_amount_snapshot) OVER (PARTITION BY order_id) AS saved_net_total,
           bool_and(net_amount_snapshot IS NOT NULL) OVER (PARTITION BY order_id) AS all_saved,
           row_number() OVER (PARTITION BY order_id ORDER BY id) AS position
    FROM order_items i
), shares AS (
    SELECT w.*, f.merchandise_amount,
           CASE WHEN line_total>0 THEN trunc(f.merchandise_amount*w.subtotal/line_total,2)
                ELSE 0 END AS share
    FROM weights w JOIN order_reporting_facts f ON f.id=w.order_id
), ranked AS (
    SELECT shares.*,sum(share) OVER (PARTITION BY order_id) AS shares_total,
           row_number() OVER (PARTITION BY order_id ORDER BY
             CASE WHEN merchandise_amount*subtotal>share*line_total THEN 0 ELSE 1 END,id) AS residual_position
    FROM shares
), allocated AS (
    SELECT ranked.*, CASE WHEN all_saved AND saved_net_total=merchandise_amount THEN net_amount_snapshot
        WHEN line_total=0 THEN CASE WHEN position=1 THEN merchandise_amount ELSE 0 END
        ELSE share + CASE WHEN merchandise_amount*subtotal>share*line_total
                    AND residual_position<=round((merchandise_amount-shares_total)*100) THEN 0.01 ELSE 0 END END AS net_amount
    FROM ranked
)
SELECT order_id,id AS item_id,product_id,product_name_snapshot AS product_name,variant_image_snapshot AS image_url,
       category_id_snapshot AS category_id,coalesce(category_name_snapshot,'Không xác định') AS category_name,
       (category_id_snapshot IS NULL OR NOT all_saved OR saved_net_total<>merchandise_amount OR line_total<>merchandise_amount+
           (SELECT discount_amount FROM orders WHERE orders.id=allocated.order_id)) AS historical_approximation,
       quantity,net_amount
FROM allocated;

-- Catalog-owned eligibility projection, consumed by Inventory's aggregate reader.
CREATE VIEW catalog_active_skus AS
SELECT v.id AS variant_id FROM product_variants v JOIN products p ON p.id=v.product_id
WHERE p.status='ACTIVE' AND v.is_active=true;

CREATE VIEW order_reporting_events AS
SELECT id AS order_id,user_id,payment_method,recognized_at AS event_at,'SALE'::text AS kind,merchandise_amount AS amount
FROM order_reporting_facts WHERE recognized_at IS NOT NULL
UNION ALL
SELECT f.id,f.user_id,f.payment_method,r.decided_at,'RETURN'::text,f.merchandise_amount
FROM order_reporting_facts f JOIN order_returns r ON r.order_id=f.id
WHERE r.status='APPROVED';

CREATE VIEW order_reporting_line_events AS
SELECT e.*,l.item_id,l.product_id,coalesce(l.product_name,'Không xác định') AS product_name,l.image_url,
       l.category_id,coalesce(l.category_name,'Không xác định') AS category_name,
       coalesce(l.historical_approximation,true) AS historical_approximation,
       coalesce(l.quantity,0) AS quantity,coalesce(l.net_amount,e.amount) AS line_amount
FROM order_reporting_events e LEFT JOIN order_reporting_lines l ON l.order_id=e.order_id;
