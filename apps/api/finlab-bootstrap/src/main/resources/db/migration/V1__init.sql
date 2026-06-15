-- Flyway 基线。后续按切片新增 V2__*.sql ...
-- S1 将建：account_set / coa / voucher / voucher_entry / account_balance
-- 所有业务表含 tenant_id, account_set_id, created_*, updated_*, deleted_at, version
SELECT 1;
