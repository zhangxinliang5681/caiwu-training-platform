// 人民币金额转中文大写（财务凭证用）。按整数分计算，避免浮点误差（金额计算红线）。

const DIGIT = ['零', '壹', '贰', '叁', '肆', '伍', '陆', '柒', '捌', '玖']
const SMALL_UNIT = ['', '拾', '佰', '仟']
const BIG_UNIT = ['', '万', '亿', '兆']

/** 把一个 0–9999 的整数节转为大写（如 1001 → 壹仟零壹）。 */
function section(num: number): string {
  let str = ''
  let pendingZero = false
  let pos = 0
  while (num > 0) {
    const d = num % 10
    if (d === 0) {
      if (str !== '') pendingZero = true
    } else {
      if (pendingZero) { str = '零' + str; pendingZero = false }
      str = DIGIT[d] + SMALL_UNIT[pos] + str
    }
    num = Math.floor(num / 10)
    pos++
  }
  return str
}

/** 金额（元，最多 2 位小数）→ 中文大写。0 → 零元整。 */
export function rmbUpper(money: number): string {
  if (!isFinite(money)) return ''
  const cents = Math.round(Math.abs(money) * 100)
  if (cents === 0) return '零元整'
  const head = money < 0 ? '负' : ''
  let yuan = Math.floor(cents / 100)
  const jiao = Math.floor(cents / 10) % 10
  const fen = cents % 10

  // 整数部分（按万/亿分节）
  let intStr = ''
  if (yuan > 0) {
    const sections: { str: string; full: number; idx: number }[] = []
    let idx = 0
    while (yuan > 0) {
      const sec = yuan % 10000
      sections.unshift({ str: section(sec), full: sec, idx })
      yuan = Math.floor(yuan / 10000)
      idx++
    }
    for (let k = 0; k < sections.length; k++) {
      const { str, full, idx: gi } = sections[k]
      if (full === 0) continue
      if (k > 0 && full < 1000) intStr += '零' // 跨节缺千位补零（如 壹亿零壹万）
      intStr += str + BIG_UNIT[gi]
    }
    intStr += '元'
  }

  // 角分
  let fracStr = ''
  if (jiao) fracStr += DIGIT[jiao] + '角'
  if (fen) {
    if (jiao === 0 && intStr !== '') fracStr += '零' // 元后直接到分（如 壹佰元零伍分）
    fracStr += DIGIT[fen] + '分'
  }
  if (!fracStr) fracStr = '整'

  return head + intStr + fracStr
}
