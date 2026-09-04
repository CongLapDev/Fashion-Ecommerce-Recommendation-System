CREATE INDEX idx_users_status ON users(status);
CREATE INDEX idx_users_unverified_created_at
    ON users(created_at) WHERE email_verified_at IS NULL;

CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens(user_id);
CREATE INDEX idx_refresh_tokens_expires_at ON refresh_tokens(expires_at);
CREATE INDEX idx_email_verification_user_id ON email_verification_tokens(user_id);
CREATE INDEX idx_email_verification_expires_at ON email_verification_tokens(expires_at);
CREATE INDEX idx_pw_reset_user_id ON password_reset_tokens(user_id);
CREATE INDEX idx_pw_reset_expires_at ON password_reset_tokens(expires_at);

CREATE INDEX idx_addresses_user_id ON addresses(user_id);
CREATE INDEX idx_audit_user_id ON security_audit_logs(user_id);
CREATE INDEX idx_audit_event_type ON security_audit_logs(event_type);
CREATE INDEX idx_audit_created_at ON security_audit_logs(created_at);

CREATE INDEX idx_categories_parent_id ON categories(parent_id);
CREATE INDEX idx_variants_product_id ON product_variants(product_id);
CREATE INDEX idx_images_product_id ON product_images(product_id);

CREATE INDEX idx_orders_user_id ON orders(user_id);
CREATE INDEX idx_orders_status ON orders(status);
CREATE INDEX idx_order_items_order_id ON order_items(order_id);
CREATE INDEX idx_status_history_order ON order_status_history(order_id);

CREATE INDEX idx_payment_order_id ON payment_transactions(order_id);
CREATE INDEX idx_payment_status ON payment_transactions(status);
CREATE INDEX idx_reviews_product_id ON reviews(product_id);

CREATE INDEX idx_notifications_user_id ON notifications(user_id);
CREATE INDEX idx_notifications_user_unread
    ON notifications(user_id, is_read) WHERE is_read = FALSE;

CREATE INDEX idx_products_category ON products(category_id);
CREATE INDEX idx_products_brand ON products(brand_id);
CREATE INDEX idx_products_status_category ON products(status, category_id);
CREATE INDEX idx_products_status_brand ON products(status, brand_id);
CREATE INDEX idx_products_status_price ON products(status, base_price);
CREATE INDEX idx_products_status_gender ON products(status, gender);

CREATE INDEX idx_products_trending ON products(total_sold DESC)
    WHERE status = 'ACTIVE';
CREATE INDEX idx_products_newest ON products(created_at DESC)
    WHERE status = 'ACTIVE';
CREATE INDEX idx_products_top_rated ON products(avg_rating DESC)
    WHERE status = 'ACTIVE' AND review_count > 0;

CREATE INDEX idx_products_recommendation ON products(status, gender, style, base_price)
    WHERE status = 'ACTIVE';

CREATE INDEX idx_products_search ON products
    USING GIN (to_tsvector('simple', name || ' ' || COALESCE(description, '')));

CREATE INDEX idx_orders_user_status ON orders(user_id, status);
CREATE INDEX idx_orders_status_date ON orders(status, ordered_at DESC);

CREATE INDEX idx_events_user_type_date
    ON user_events(user_id, event_type, created_at DESC);
CREATE INDEX idx_events_product ON user_events(product_id) WHERE product_id IS NOT NULL;
CREATE INDEX idx_events_user_created ON user_events(user_id, created_at DESC);
CREATE INDEX idx_events_session_id ON user_events(session_id)
    WHERE session_id IS NOT NULL AND user_id IS NULL;

CREATE INDEX idx_rec_logs_user_type
    ON recommendation_logs(user_id, type, created_at);

CREATE INDEX idx_reviews_product_status ON reviews(product_id, status);
