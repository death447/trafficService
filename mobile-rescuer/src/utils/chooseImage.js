import { isDingTalk } from './dingtalk/env.js'
import { dingTalkChooseImage } from './dingtalk/jsapi.js'

/**
 * Cross-platform image picker. Returns local temp path array for uploadFile.
 * DingTalk: biz.util.chooseImage; otherwise uni.chooseImage.
 * @param {{ count?: number, sourceType?: string[], sizeType?: string[] }} [options]
 * @returns {Promise<string[]>}
 */
export function chooseImage({ count = 1, sourceType = ['camera', 'album'], sizeType } = {}) {
  if (isDingTalk()) {
    return dingTalkChooseImage({ count, sourceType })
  }
  return new Promise((resolve, reject) => {
    uni.chooseImage({
      count,
      sourceType,
      ...(sizeType ? { sizeType } : {}),
      success: (res) => resolve(res.tempFilePaths || []),
      fail: reject
    })
  })
}
