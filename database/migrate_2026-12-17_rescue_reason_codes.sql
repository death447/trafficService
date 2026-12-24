-- Map legacy Chinese rescue reasons already stored on detained_vehicle.
-- Safe to re-run. Does not touch jl_car and does not delete rows.

SET NAMES utf8mb4;

UPDATE detained_vehicle
SET rescue_reason = CASE rescue_reason
    WHEN '事故' THEN 'ACCIDENT'
    WHEN '违法' THEN 'ILLEGAL'
    WHEN '救援' THEN 'RESCUE'
    ELSE rescue_reason
END
WHERE rescue_reason IN ('事故', '违法', '救援');
