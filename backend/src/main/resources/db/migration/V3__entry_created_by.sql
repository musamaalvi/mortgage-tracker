-- Who added each payment (the username from their login token). Existing rows predate this, so it's nullable.
ALTER TABLE entry
ADD COLUMN created_by VARCHAR(100);
