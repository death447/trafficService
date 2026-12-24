import { isDingTalk } from './dingtalk/env.js'
import { dingTalkChooseImage } from './dingtalk/jsapi.js'
import { prepareUploadPath } from './heicImage.js'

async function preparePaths(paths) {
  const prepared = []
  try {
    for (const path of paths || []) {
      prepared.push(await prepareUploadPath(path))
    }
    return prepared
  } catch (_) {
    uni.showToast({ title: 'HEIC 照片转换失败', icon: 'none' })
    throw new Error('HEIC 照片转换失败')
  }
}

/**
 * Cross-platform image picker. Returns local temp path array for uploadFile.
 * DingTalk: biz.util.chooseImage; otherwise uni.chooseImage.
 * @param {{ count?: number, sourceType?: string[], sizeType?: string[] }} [options]
 * @returns {Promise<string[]>}
 */
export function chooseImage({ count = 1, sourceType = ['camera', 'album'], sizeType } = {}) {
  if (isDingTalk()) {
    return dingTalkChooseImage({ count, sourceType }).then(preparePaths)
  }
  return new Promise((resolve, reject) => {
    uni.chooseImage({
      count,
      sourceType,
      ...(sizeType ? { sizeType } : {}),
      success: (res) => {
        preparePaths(res.tempFilePaths || []).then(resolve).catch(reject)
      },
      fail: reject
    })
  })
}
