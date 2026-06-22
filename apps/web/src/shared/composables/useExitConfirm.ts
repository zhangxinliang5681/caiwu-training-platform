import { onBeforeRouteLeave } from 'vue-router'
import { ElMessageBox } from 'element-plus'

/**
 * 实训工作区「离开确认」：在工作区组件 setup 里调用。
 * 当 shouldConfirm() 为真（已开始作答/已建题）时，切换到其它页面前弹确认，防止误退丢失未提交作答。
 * 用户选「退出」放行，选「留在本页」取消导航。
 */
export function useExitConfirm(
  shouldConfirm: () => boolean,
  message = '确定退出当前实训吗？未提交的作答可能丢失。',
) {
  onBeforeRouteLeave(async () => {
    if (!shouldConfirm()) return true
    try {
      await ElMessageBox.confirm(message, '退出实训', {
        confirmButtonText: '退出', cancelButtonText: '留在本页', type: 'warning',
      })
      return true
    } catch {
      return false // 取消 → 阻止导航，留在工作区
    }
  })
}
