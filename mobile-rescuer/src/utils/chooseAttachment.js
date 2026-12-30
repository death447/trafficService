import { chooseImage } from './chooseImage.js'
import { prepareUploadFile } from './heicImage.js'

function fileNameFromPath(path) {
  const text = String(path || '')
  const slash = Math.max(text.lastIndexOf('/'), text.lastIndexOf('\\'))
  return slash >= 0 ? text.slice(slash + 1) : text
}

export async function choosePhotos(options) {
  const paths = await chooseImage(options)
  return (paths || []).map((path) => ({ path, name: fileNameFromPath(path) }))
}

export function chooseFiles({ count = 1 } = {}) {
  return new Promise((resolve, reject) => {
    if (typeof document === 'undefined') {
      reject(new Error('当前环境不能选择文件'))
      return
    }
    const input = document.createElement('input')
    input.type = 'file'
    input.multiple = count > 1
    input.onchange = async () => {
      try {
        const files = Array.from(input.files || []).slice(0, count)
        const items = []
        for (const file of files) {
          const prepared = await prepareUploadFile(file)
          const named = prepared instanceof File ? prepared : file
          items.push({
            path: URL.createObjectURL(named),
            name: named.name || file.name || '附件',
            file: named
          })
        }
        resolve(items)
      } catch (err) {
        uni.showToast({ title: '文件读取失败', icon: 'none' })
        reject(err)
      }
    }
    input.click()
  })
}
