-- EyeStore Flyway V4: Account Retention & Soft-Delete, Persistent Chat,
-- Admin Broadcast Announcements, User Avatar/Profile Background Presets,
-- Product Reviews, Verified Purchase Comments, Helpful Like/Dislike Votes

-- 1. Upgrade Users table with retention and avatar/profile styling columns
ALTER TABLE users ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ;
ALTER TABLE users ADD COLUMN IF NOT EXISTS purge_at TIMESTAMPTZ;
ALTER TABLE users ADD COLUMN IF NOT EXISTS deleted_by VARCHAR(64);
ALTER TABLE users ADD COLUMN IF NOT EXISTS delete_reason TEXT;
ALTER TABLE users ADD COLUMN IF NOT EXISTS avatar_preset_id VARCHAR(64);
ALTER TABLE users ADD COLUMN IF NOT EXISTS avatar_url TEXT;
ALTER TABLE users ADD COLUMN IF NOT EXISTS profile_bg_preset_id VARCHAR(64);
ALTER TABLE users ADD COLUMN IF NOT EXISTS profile_bg_url TEXT;

CREATE INDEX IF NOT EXISTS idx_users_status_purge ON users(status, purge_at);

-- 2. Persistent Chat Tables (Guest-Seller, Customer-Seller, Seller-Admin)
CREATE TABLE IF NOT EXISTS conversations (
    id VARCHAR(64) PRIMARY KEY,
    conversation_type VARCHAR(40) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    assigned_seller_id VARCHAR(64) REFERENCES users(id) ON DELETE SET NULL,
    user_id VARCHAR(64) REFERENCES users(id) ON DELETE SET NULL,
    guest_session_id VARCHAR(128),
    guest_access_token VARCHAR(128),
    last_message_text TEXT,
    last_message_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_conversations_type_status ON conversations(conversation_type, status);
CREATE INDEX IF NOT EXISTS idx_conversations_user ON conversations(user_id, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_conversations_guest_token ON conversations(guest_access_token);
CREATE INDEX IF NOT EXISTS idx_conversations_assigned_seller ON conversations(assigned_seller_id, updated_at DESC);

CREATE TABLE IF NOT EXISTS messages (
    id VARCHAR(64) PRIMARY KEY,
    conversation_id VARCHAR(64) NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    sender_type VARCHAR(40) NOT NULL,
    sender_id VARCHAR(64),
    sender_name VARCHAR(150),
    content TEXT NOT NULL,
    message_type VARCHAR(30) NOT NULL DEFAULT 'TEXT',
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_messages_conv_created ON messages(conversation_id, created_at ASC);
CREATE INDEX IF NOT EXISTS idx_messages_unread ON messages(conversation_id, is_read);

-- 3. Broadcast Announcements (Targeting registered accounts, excluding guests)
CREATE TABLE IF NOT EXISTS announcements (
    id VARCHAR(64) PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    banner_url TEXT,
    type VARCHAR(50) NOT NULL DEFAULT 'PROMOTION',
    target_role VARCHAR(50) NOT NULL DEFAULT 'ALL_REGISTERED',
    status VARCHAR(30) NOT NULL DEFAULT 'PUBLISHED',
    starts_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ,
    created_by VARCHAR(64) NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_announcements_status_dates ON announcements(status, starts_at, expires_at);

CREATE TABLE IF NOT EXISTS announcement_recipients (
    id VARCHAR(64) PRIMARY KEY,
    announcement_id VARCHAR(64) NOT NULL REFERENCES announcements(id) ON DELETE CASCADE,
    user_id VARCHAR(64) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    read_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_announcement_user UNIQUE (announcement_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_announcement_recipients_user ON announcement_recipients(user_id, is_read, created_at DESC);

-- 4. Product Reviews (Verified buyer, 1 review per OrderItem)
CREATE TABLE IF NOT EXISTS product_reviews (
    id VARCHAR(64) PRIMARY KEY,
    product_id VARCHAR(64) NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    order_item_id VARCHAR(64) NOT NULL REFERENCES order_items(id),
    order_id VARCHAR(64) NOT NULL REFERENCES orders(id),
    customer_id VARCHAR(64) NOT NULL REFERENCES users(id),
    customer_name_snapshot VARCHAR(150),
    customer_avatar_snapshot TEXT,
    rating INT NOT NULL CHECK (rating >= 1 AND rating <= 5),
    content TEXT NOT NULL,
    verified_purchase BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(30) NOT NULL DEFAULT 'APPROVED',
    like_count INT NOT NULL DEFAULT 0,
    dislike_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_product_reviews_order_item UNIQUE (order_item_id)
);

CREATE INDEX IF NOT EXISTS idx_product_reviews_prod_status ON product_reviews(product_id, status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_product_reviews_customer ON product_reviews(customer_id);

CREATE TABLE IF NOT EXISTS review_images (
    id VARCHAR(64) PRIMARY KEY,
    review_id VARCHAR(64) NOT NULL REFERENCES product_reviews(id) ON DELETE CASCADE,
    image_url TEXT NOT NULL,
    sort_order INT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_review_images_review ON review_images(review_id, sort_order ASC);

CREATE TABLE IF NOT EXISTS review_comments (
    id VARCHAR(64) PRIMARY KEY,
    review_id VARCHAR(64) NOT NULL REFERENCES product_reviews(id) ON DELETE CASCADE,
    user_id VARCHAR(64) NOT NULL REFERENCES users(id),
    user_name VARCHAR(150) NOT NULL,
    user_role VARCHAR(50) NOT NULL,
    content TEXT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'APPROVED',
    like_count INT NOT NULL DEFAULT 0,
    dislike_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_review_comments_review ON review_comments(review_id, created_at ASC);

CREATE TABLE IF NOT EXISTS review_votes (
    id VARCHAR(64) PRIMARY KEY,
    review_id VARCHAR(64) NOT NULL REFERENCES product_reviews(id) ON DELETE CASCADE,
    user_id VARCHAR(64) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    vote_type VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_review_vote_user UNIQUE (review_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_review_votes_review ON review_votes(review_id, vote_type);

CREATE TABLE IF NOT EXISTS comment_votes (
    id VARCHAR(64) PRIMARY KEY,
    comment_id VARCHAR(64) NOT NULL REFERENCES review_comments(id) ON DELETE CASCADE,
    user_id VARCHAR(64) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    vote_type VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_comment_vote_user UNIQUE (comment_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_comment_votes_comment ON comment_votes(comment_id, vote_type);
