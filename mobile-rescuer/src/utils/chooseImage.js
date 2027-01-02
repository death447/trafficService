import { isDingTalk } from './dingtalk/env.js'
import { dingTalkChooseImage } from './dingtalk/jsapi.js'
import { prepareUploadPath } from './heicImage.js'
import { pickedAttachment } from './pickedAttachment.js'

async function preparePicks(items) {
  const prepared = []
  try {
    for (const item of items || []) {
      const nextPath = await prepareUploadPath(item.path)
      if (nextPath !== item.path) {
        prepared.push({ path: nextPath, name: 'photo.jpg' })
      } else {
        prepared.push(item)
      }
    }
    return prepared
  } catch (_) {
    uni.showToast({ title: 'HEIC 照片转换失败', icon: 'none' })
    throw new Error('HEIC 照片转换失败')
  }
}

function picksFromChooseResult(res) {
  const files = Array.isArray(res?.tempFiles) ? res.tempFiles : []
  const paths = Array.isArray(res?.tempFilePaths) ? res.tempFilePaths : []
  if (files.length) {
    return files.map((file, index) => pickedAttachment(file.path || paths[index], file))
  }
  return paths.map((path) => pickedAttachment(path))
}

/**
 * Cross-platform image picker. Returns local temp path array for uploadFile.
 * DingTalk: biz.util.chooseImage; otherwise uni.chooseImage.
 * @param {{ count?: number, sourceType?: string[], sizeType?: string[] }} [options]
 * @returns {Promise<string[]>}
 */
export function chooseImage(options) {
  return chooseImagePicks(options).then((items) => items.map((item) => item.path))
}

export function chooseImagePicks({ count = 1, sourceType = ['camera', 'album'], sizeType } = {}) {
  if (isDingTalk()) {
    return dingTalkChooseImage({ count, sourceType }).then((paths) =>
      preparePicks((paths || []).map((path) => pickedAttachment(path)))
    )
  }
  return new Promise((resolve, reject) => {
    uni.chooseImage({
      count,
      sourceType,
      ...(sizeType ? { sizeType } : {}),
      success: (res) => {
        preparePicks(picksFromChooseResult(res)).then(resolve).catch(reject)
      },
      fail: reject
    })
  })
}
