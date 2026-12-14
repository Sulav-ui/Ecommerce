USE ecommerce_db;

-- ==========================================
-- 1. VALIDATE RATING RANGE
-- ==========================================

ALTER TABLE reviews
ADD CONSTRAINT chk_review_rating
CHECK (rating BETWEEN 1 AND 5);


-- ==========================================
-- 2. VALIDATE REVIEW TITLE
-- ==========================================

ALTER TABLE reviews
ADD CONSTRAINT chk_review_title
CHECK (CHAR_LENGTH(TRIM(title)) > 0);


-- ==========================================
-- 3. VALIDATE REVIEW COMMENT
-- ==========================================

ALTER TABLE reviews
ADD CONSTRAINT chk_review_comment
CHECK (CHAR_LENGTH(TRIM(comment)) > 0);


-- ==========================================
-- 4. VALIDATE REVIEW STATUS
-- ==========================================

ALTER TABLE reviews
ADD CONSTRAINT chk_review_status
CHECK (
    review_status IN (
        'PENDING',
        'APPROVED',
        'REJECTED'
    )
);


-- ==========================================
-- 5. VALIDATE VERIFIED PURCHASE
-- ==========================================

ALTER TABLE reviews
ADD CONSTRAINT chk_review_verified_purchase
CHECK (verified_purchase = 1);


-- ==========================================
-- 6. VALIDATE REJECTION REASON
-- ==========================================

ALTER TABLE reviews
ADD CONSTRAINT chk_review_rejection_reason
CHECK (
    review_status <> 'REJECTED'
    OR (
        rejection_reason IS NOT NULL
        AND CHAR_LENGTH(TRIM(rejection_reason)) > 0
    )
);


-- ==========================================
-- 7. VALIDATE MODERATION INFORMATION
-- ==========================================

ALTER TABLE reviews
ADD CONSTRAINT chk_review_moderation
CHECK (
    (
        review_status = 'PENDING'
        AND moderated_by IS NULL
        AND moderated_at IS NULL
    )
    OR
    (
        review_status IN ('APPROVED', 'REJECTED')
        AND moderated_by IS NOT NULL
        AND moderated_at IS NOT NULL
    )
);


-- ==========================================
-- 8. VALIDATE SOFT DELETION
-- ==========================================

ALTER TABLE reviews
ADD CONSTRAINT chk_review_soft_delete
CHECK (
    (
        is_deleted = 0
        AND deleted_at IS NULL
    )
    OR
    (
        is_deleted = 1
        AND deleted_at IS NOT NULL
    )
);