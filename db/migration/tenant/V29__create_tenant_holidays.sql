-- Phase 6.2 — Public holidays per tenant (deferred Phase 6.1 stretch goal)
-- A holiday date is treated as a non-working day by the business-hours-aware SLA timer,
-- so SLA countdowns pause on company holidays. Configured per tenant by COMPANY_ADMIN or
-- IT_MANAGER via /api/sla/holidays. No seed rows — holidays are company-specific.
CREATE TABLE tenant_holidays (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    holiday_date DATE NOT NULL UNIQUE,
    label VARCHAR(100)
);

CREATE INDEX idx_tenant_holidays_date ON tenant_holidays (holiday_date);
