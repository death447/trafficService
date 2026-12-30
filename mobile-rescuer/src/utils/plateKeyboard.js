'use strict'

const PROVINCE_ROWS = [
  ['京', '沪', '粤', '津', '冀', '豫', '云', '辽', '黑', '湘'],
  ['皖', '鲁', '苏', '浙', '赣', '鄂', '桂', '甘', '晋', '陕'],
  ['蒙', '吉', '闽', '贵', '渝', '川', '青', '琼', '宁', '挂'],
  ['藏', '港', '澳', '新', '使', '学']
]

const LETTER_ROWS = [
  ['1', '2', '3', '4', '5', '6', '7', '8', '9', '0'],
  ['Q', 'W', 'E', 'R', 'T', 'Y', 'U', 'I', 'O', 'P'],
  ['A', 'S', 'D', 'F', 'G', 'H', 'J', 'K', 'L', 'Z'],
  ['X', 'C', 'V', 'B', 'N', 'M']
]

function openPlateKeyboard(current) {
  const draft = String(current || '')
  return {
    draft,
    mode: draft ? 'en' : 'zh'
  }
}

function pressPlateKey(state, key) {
  const next = { draft: state.draft, mode: state.mode }
  if (key === 'delete') {
    next.draft = next.draft.slice(0, -1)
    return next
  }
  if (key === 'toggle') {
    next.mode = next.mode === 'zh' ? 'en' : 'zh'
    return next
  }
  next.draft += key
  if (next.mode === 'zh') next.mode = 'en'
  return next
}

function confirmPlateKeyboard(state) {
  return state.draft
}

function cancelPlateKeyboard() {
  return null
}

module.exports = {
  PROVINCE_ROWS,
  LETTER_ROWS,
  openPlateKeyboard,
  pressPlateKey,
  confirmPlateKeyboard,
  cancelPlateKeyboard
}
