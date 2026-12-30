const test = require('node:test')
const assert = require('node:assert/strict')
const {
  PROVINCE_ROWS,
  LETTER_ROWS,
  openPlateKeyboard,
  pressPlateKey,
  confirmPlateKeyboard,
  cancelPlateKeyboard
} = require('./plateKeyboard.js')

test('province page matches the old mini-program layout', () => {
  assert.deepEqual(PROVINCE_ROWS, [
    ['京', '沪', '粤', '津', '冀', '豫', '云', '辽', '黑', '湘'],
    ['皖', '鲁', '苏', '浙', '赣', '鄂', '桂', '甘', '晋', '陕'],
    ['蒙', '吉', '闽', '贵', '渝', '川', '青', '琼', '宁', '挂'],
    ['藏', '港', '澳', '新', '使', '学']
  ])
})

test('letter page keeps digits letters and includes I and O', () => {
  assert.deepEqual(LETTER_ROWS[0], ['1', '2', '3', '4', '5', '6', '7', '8', '9', '0'])
  assert.deepEqual(LETTER_ROWS[1], ['Q', 'W', 'E', 'R', 'T', 'Y', 'U', 'I', 'O', 'P'])
  assert.deepEqual(LETTER_ROWS[2], ['A', 'S', 'D', 'F', 'G', 'H', 'J', 'K', 'L', 'Z'])
  assert.deepEqual(LETTER_ROWS[3], ['X', 'C', 'V', 'B', 'N', 'M'])
})

test('empty plate opens on the province page', () => {
  const state = openPlateKeyboard('')
  assert.equal(state.mode, 'zh')
  assert.equal(state.draft, '')
})

test('existing plate opens on the letter page and can be edited', () => {
  let state = openPlateKeyboard('皖WE')
  assert.equal(state.mode, 'en')
  state = pressPlateKey(state, '1')
  assert.equal(state.draft, '皖WE1')
  state = pressPlateKey(state, 'delete')
  assert.equal(state.draft, '皖WE')
})

test('province key switches to letters and confirm returns the draft', () => {
  let state = openPlateKeyboard('')
  state = pressPlateKey(state, '浙')
  assert.equal(state.draft, '浙')
  assert.equal(state.mode, 'en')
  state = pressPlateKey(state, 'A')
  assert.equal(confirmPlateKeyboard(state), '浙A')
})

test('cancel leaves the original plate unused by the caller', () => {
  const state = pressPlateKey(openPlateKeyboard('皖WE'), '9')
  assert.equal(cancelPlateKeyboard(state), null)
  assert.equal(state.draft, '皖WE9')
})

test('toggle switches between province and letter pages', () => {
  let state = openPlateKeyboard('浙A')
  state = pressPlateKey(state, 'toggle')
  assert.equal(state.mode, 'zh')
  state = pressPlateKey(state, 'toggle')
  assert.equal(state.mode, 'en')
})
