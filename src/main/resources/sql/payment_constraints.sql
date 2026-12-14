USE ecommerce_db;

-- ==========================================
-- 1. PAYMENT CONSTRAINTS
-- ==========================================

ALTER TABLE payments
ADD CONSTRAINT chk_payment_amount
CHECK (amount > 0);

ALTER TABLE payments
ADD CONSTRAINT chk_payment_paid_amount
CHECK (paid_amount >= 0);

ALTER TABLE payments
ADD CONSTRAINT chk_payment_refunded_amount
CHECK (refunded_amount >= 0);

ALTER TABLE payments
ADD CONSTRAINT chk_payment_paid_limit
CHECK (paid_amount <= amount);

ALTER TABLE payments
ADD CONSTRAINT chk_payment_refund_limit
CHECK (refunded_amount <= paid_amount);


-- ==========================================
-- 2. PAYMENT TRANSACTION CONSTRAINTS
-- ==========================================

ALTER TABLE payment_transactions
ADD CONSTRAINT chk_transaction_amount
CHECK (amount > 0);

ALTER TABLE payment_transactions
ADD CONSTRAINT chk_transaction_attempt_number
CHECK (attempt_number >= 1);


-- ==========================================
-- 3. PAYMENT REFUND CONSTRAINTS
-- ==========================================

ALTER TABLE payment_refunds
ADD CONSTRAINT chk_refund_amount
CHECK (amount > 0);


-- ==========================================
-- 4. WEBHOOK EVENT CONSTRAINTS
-- ==========================================

ALTER TABLE payment_webhook_events
ADD CONSTRAINT chk_webhook_processing_attempts
CHECK (processing_attempts >= 0);


-- ==========================================
-- 5. PAYMENT CURRENCY CONSTRAINTS
-- ==========================================

ALTER TABLE payments
ADD CONSTRAINT chk_payment_currency
CHECK (CHAR_LENGTH(currency) = 3);

ALTER TABLE payment_transactions
ADD CONSTRAINT chk_transaction_currency
CHECK (CHAR_LENGTH(currency) = 3);

ALTER TABLE payment_refunds
ADD CONSTRAINT chk_refund_currency
CHECK (CHAR_LENGTH(currency) = 3);