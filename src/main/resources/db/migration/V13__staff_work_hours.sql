ALTER TABLE staff ADD COLUMN work_type VARCHAR(16);
ALTER TABLE staff ADD CONSTRAINT staff_work_type_check
  CHECK (work_type IS NULL OR work_type IN ('NATIONAL','SERVICE4','SERVICE6'));
ALTER TABLE staff ADD COLUMN prior_minutes INTEGER DEFAULT 0 NOT NULL;
ALTER TABLE staff ADD CONSTRAINT staff_prior_minutes_check
  CHECK (prior_minutes BETWEEN 0 AND 30000 AND MOD(prior_minutes,30) = 0);
