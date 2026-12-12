ALTER TABLE receipt_scans
    DROP CONSTRAINT IF EXISTS receipt_scans_receipt_fingerprint_key;

ALTER TABLE receipt_scans
    ADD COLUMN barcode_hash VARCHAR(64),
    ADD COLUMN rejection_reason VARCHAR(40),
    ADD COLUMN fallback_mode BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN image_path VARCHAR(500),
    ADD COLUMN image_deleted_at TIMESTAMP(6) WITH TIME ZONE;

UPDATE receipt_scans
SET status = 'ZAAKCEPTOWANY'
WHERE status = 'PROCESSED';

ALTER TABLE receipt_scans
    ADD CONSTRAINT chk_receipt_scans_status
        CHECK (status IN ('OCZEKUJACY', 'PRZETWARZANY', 'ZAAKCEPTOWANY', 'DO_WERYFIKACJI', 'ODRZUCONY')),
    ADD CONSTRAINT chk_receipt_scans_rejection_reason
        CHECK (rejection_reason IS NULL OR rejection_reason IN (
            'DUPLICATE_RECEIPT',
            'UNREADABLE_BARCODE',
            'ZERO_DEPOSIT',
            'VALIDATION_FAILED',
            'PROCESSING_ERROR'
        )),
    ADD CONSTRAINT chk_receipt_scans_barcode_hash_len
        CHECK (barcode_hash IS NULL OR length(barcode_hash) = 64);

CREATE UNIQUE INDEX uq_receipt_scans_active_barcode_hash
    ON receipt_scans (barcode_hash)
    WHERE barcode_hash IS NOT NULL
      AND status IN ('ZAAKCEPTOWANY', 'DO_WERYFIKACJI');

CREATE INDEX idx_receipt_scans_image_cleanup
    ON receipt_scans (scanned_at)
    WHERE image_path IS NOT NULL;