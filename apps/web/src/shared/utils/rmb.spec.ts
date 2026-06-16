import { describe, it, expect } from 'vitest'
import { rmbUpper } from './rmb'

describe('rmbUpper 大写金额', () => {
  it('零与整', () => {
    expect(rmbUpper(0)).toBe('零元整')
    expect(rmbUpper(10000)).toBe('壹万元整')
  })
  it('设计文档示例 113000 → 壹拾壹万叁仟元整', () => {
    expect(rmbUpper(113000)).toBe('壹拾壹万叁仟元整')
  })
  it('内部零 1001 → 壹仟零壹元整', () => {
    expect(rmbUpper(1001)).toBe('壹仟零壹元整')
  })
  it('角分 1234.56', () => {
    expect(rmbUpper(1234.56)).toBe('壹仟贰佰叁拾肆元伍角陆分')
  })
  it('元后直接到分 100.05 → 壹佰元零伍分', () => {
    expect(rmbUpper(100.05)).toBe('壹佰元零伍分')
  })
  it('跨节补零 100010000 → 壹亿零壹万元整', () => {
    expect(rmbUpper(100010000)).toBe('壹亿零壹万元整')
  })
  it('浮点不丢精度 0.07', () => {
    expect(rmbUpper(0.07)).toBe('柒分')
  })
  it('负数', () => {
    expect(rmbUpper(-50)).toBe('负伍拾元整')
  })
})
