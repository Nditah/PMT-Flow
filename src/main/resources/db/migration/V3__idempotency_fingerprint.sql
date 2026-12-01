-- Allow the idempotency row to be inserted before the process key is known,
-- and record a fingerprint of the request body so a reused key cannot
-- silently run a different order.
ALTER TABLE idempotency_record ALTER COLUMN process_instance_key DROP NOT NULL;
ALTER TABLE idempotency_record ADD COLUMN request_fingerprint VARCHAR(64);
