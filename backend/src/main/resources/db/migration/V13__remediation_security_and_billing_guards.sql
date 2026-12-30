-- =====================================================================
-- NexERP Schema Migration V13 — Security & Financial Remediation
-- 1. FIN-01: Backfill missing tenant_subscriptions rows (TRIALING 14d)
-- 2. RBAC-04: Make AUDIT a free core module so insiders cannot hide logs
-- 3. FIN-08: Prevent invoice overpayment at the database engine level
-- =====================================================================

-- 1. Backfill any tenant lacking a subscription row (fail-closed prep)
INSERT INTO tenant_subscriptions (
    tenant_id, billing_cycle, provider, status, currency, monthly_total, trial_ends_at, current_period_end
)
SELECT
    t.id,
    'MONTHLY',
    'RAZORPAY',
    'TRIALING',
    t.currency,
    COALESCE((
        SELECT SUM(tm.monthly_price_snapshot)
          FROM tenant_modules tm
         WHERE tm.tenant_id = t.id AND tm.status = 'ACTIVE'
    ), 0.00),
    now() + interval '14 days',
    now() + interval '14 days'
FROM tenants t
WHERE NOT EXISTS (
    SELECT 1 FROM tenant_subscriptions s WHERE s.tenant_id = t.id
);

-- 2. Make AUDIT a core non-disableable module (zero extra charge, prevents concealment)
UPDATE erp_modules
   SET is_core = TRUE,
       monthly_price = 0.00
 WHERE code = 'AUDIT';

UPDATE tenant_modules
   SET status = 'ACTIVE',
       disabled_at = NULL,
       monthly_price_snapshot = 0.00
 WHERE module_code = 'AUDIT';

-- 3. DB-level guard preventing invoice overpayment under concurrency
ALTER TABLE invoices
    DROP CONSTRAINT IF EXISTS chk_invoices_amount_paid_lte_total;
ALTER TABLE invoices
    ADD CONSTRAINT chk_invoices_amount_paid_lte_total
    CHECK (amount_paid <= total_amount);
