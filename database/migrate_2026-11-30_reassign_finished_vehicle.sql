-- 同一工单、同一救援车可以有多条终态派车记录。
-- 进行中（DISPATCHED / ACCEPTED）仍然只能有一条。

ALTER TABLE dispatch_vehicle_assignment
    DROP INDEX uk_order_vehicle;

ALTER TABLE dispatch_vehicle_assignment
    ADD COLUMN active_vehicle_id BIGINT
        GENERATED ALWAYS AS (
            CASE WHEN status IN ('DISPATCHED', 'ACCEPTED') THEN vehicle_id ELSE NULL END
        ) STORED COMMENT '进行中派车才参与唯一约束，终态记录为空',
    ADD UNIQUE KEY uk_order_active_vehicle (dispatch_order_id, active_vehicle_id);
