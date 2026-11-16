import * as dd from 'dingtalk-jsapi'
import { getClientConfig } from '../../api/dingtalk'

/**
 * Request DingTalk free-login auth code.
 * Prefers modern dd.requestAuthCode({ corpId, clientId });
 * falls back to runtime.permission.requestAuthCode({ corpId }).
 * @returns {Promise<string>}
 */
export async function requestDingTalkAuthCode() {
  const res = await getClientConfig()
  const cfg = res?.data || {}
  const corpId = cfg.corpId
  const clientId = cfg.clientId
  if (!corpId) {
    throw new Error('dingtalk corpId missing')
  }

  if (typeof dd.requestAuthCode === 'function' && clientId) {
    try {
      const modern = await dd.requestAuthCode({ corpId, clientId })
      const code = modern?.code
      if (code) return String(code)
    } catch (_) {
      // fall through to legacy API
    }
  }

  const legacy = await dd.runtime.permission.requestAuthCode({ corpId })
  const code = legacy?.code
  if (!code) throw new Error('dingtalk authCode empty')
  return String(code)
}
