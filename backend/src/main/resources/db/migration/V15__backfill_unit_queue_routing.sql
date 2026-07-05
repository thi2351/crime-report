-- Cases submitted while DISPATCH_CASE worker was not running kept handling_unit_id NULL.
-- Mirror UnitQueueRouter.routeOnCitizenSubmit ward routing for existing open cases.
UPDATE report_cases rc
SET handling_unit_id = pu.id,
    receiving_unit_id = COALESCE(rc.receiving_unit_id, pu.id),
    status = 'NEW',
    auto_assigned = FALSE,
    version = rc.version + 1,
    updated_at = CURRENT_TIMESTAMP
FROM police_units pu
WHERE rc.deleted_at IS NULL
  AND rc.primary_officer_id IS NULL
  AND rc.handling_unit_id IS NULL
  AND rc.province_code = pu.province_code
  AND rc.ward_code = pu.ward_code
  AND pu.ward_code IS NOT NULL
  AND pu.unit_level = 'WARD'
  AND pu.unit_type = 'GENERAL_POLICE'
  AND pu.is_active = TRUE;
