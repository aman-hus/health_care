-- Run after consultations and the hospital/user tables exist.
BEGIN;
CREATE TABLE IF NOT EXISTS payment_bills (
    id BIGSERIAL PRIMARY KEY,
    hospital_id BIGINT NOT NULL REFERENCES hospitals(id),
    consultation_id BIGINT NOT NULL UNIQUE REFERENCES consultations(id),
    patient_id BIGINT NOT NULL REFERENCES users(id),
    doctor_id BIGINT NOT NULL REFERENCES users(id),
    total_paise BIGINT NOT NULL CHECK (total_paise > 0),
    plan_count INTEGER NOT NULL DEFAULT 0 CHECK (plan_count IN (0, 1, 3)),
    created_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_payment_bills_hospital ON payment_bills(hospital_id, id DESC);
CREATE TABLE IF NOT EXISTS bill_installments (
    id BIGSERIAL PRIMARY KEY,
    bill_id BIGINT NOT NULL REFERENCES payment_bills(id),
    installment_number INTEGER NOT NULL CHECK (installment_number > 0),
    amount_paise BIGINT NOT NULL CHECK (amount_paise > 0),
    razorpay_link_id VARCHAR(80) UNIQUE,
    payment_url VARCHAR(1000),
    razorpay_payment_id VARCHAR(80) UNIQUE,
    paid_at TIMESTAMPTZ,
    UNIQUE (bill_id, installment_number)
);
COMMIT;
