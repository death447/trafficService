export const HANGTAG_MODULE_PERMISSION = 'hangtag:manage'
export const HANGTAG_HOME_PATH = '/detained-vehicles/hangtags'

export function isHangtagOnlyAccount(permissions = []) {
  return Array.isArray(permissions)
    && permissions.length === 1
    && permissions[0] === HANGTAG_MODULE_PERMISSION
}

export function landingPathForPermissions(permissions = []) {
  return isHangtagOnlyAccount(permissions) ? HANGTAG_HOME_PATH : '/'
}
