-- 无作业派车收尾：事故车全部处理完后，同单其他救援车自动置为 CLOSED
-- end_reason 记录结束原因（无作业结束 / 系统自动完成），closed_at 记录无作业结束时间

ALTER TABLE dispatch_vehicle_assignment
    ADD COLUMN end_reason VARCHAR(200) NULL AFTER reject_reason,
    ADD COLUMN closed_at DATETIME NULL AFTER completed_at;

-- 历史数据修复：事故车已全部终态，但仍有活跃派车的工单
-- 1) 有认领记录但没点完成的派车 -> 自动完成
UPDATE dispatch_vehicle_assignment a
SET a.status = 'COMPLETED',
    a.completed_at = COALESCE(a.completed_at, NOW()),
    a.end_reason = '本单事故车已全部处理，系统自动完成'
WHERE a.status IN ('DISPATCHED', 'ACCEPTED')
  AND EXISTS (SELECT 1 FROM dispatch_accident_vehicle av
              WHERE av.dispatch_order_id = a.dispatch_order_id
                AND av.handle_assignment_id = a.id)
  AND NOT EXISTS (SELECT 1 FROM dispatch_accident_vehicle av2
                  WHERE av2.dispatch_order_id = a.dispatch_order_id
                    AND av2.handle_status NOT IN ('DONE', 'SELF_LEFT'));

-- 2) 一辆都没认领的活跃派车 -> 无作业结束
UPDATE dispatch_vehicle_assignment a
SET a.status = 'CLOSED',
    a.closed_at = NOW(),
    a.end_reason = '本单事故车已全部由其他救援车处理，无作业结束'
WHERE a.status IN ('DISPATCHED', 'ACCEPTED')
  AND NOT EXISTS (SELECT 1 FROM dispatch_accident_vehicle av
                  WHERE av.dispatch_order_id = a.dispatch_order_id
                    AND av.handle_assignment_id = a.id)
  AND EXISTS (SELECT 1 FROM dispatch_accident_vehicle av2
              WHERE av2.dispatch_order_id = a.dispatch_order_id)
  AND NOT EXISTS (SELECT 1 FROM dispatch_accident_vehicle av3
                  WHERE av3.dispatch_order_id = a.dispatch_order_id
                    AND av3.handle_status NOT IN ('DONE', 'SELF_LEFT'));

-- 3) 派车都已终态、事故车都已处理完，但订单仍停在活跃状态 -> 补成 COMPLETED
UPDATE dispatch_order o
SET o.status = 'COMPLETED',
    o.completed_at = COALESCE(o.completed_at, NOW())
WHERE o.status IN ('DISPATCHED', 'ACCEPTED')
  AND EXISTS (SELECT 1 FROM dispatch_accident_vehicle av
              WHERE av.dispatch_order_id = o.id)
  AND NOT EXISTS (SELECT 1 FROM dispatch_accident_vehicle av2
                  WHERE av2.dispatch_order_id = o.id
                    AND av2.handle_status NOT IN ('DONE', 'SELF_LEFT'))
  AND NOT EXISTS (SELECT 1 FROM dispatch_vehicle_assignment a
                  WHERE a.dispatch_order_id = o.id
                    AND a.status IN ('DISPATCHED', 'ACCEPTED'));
