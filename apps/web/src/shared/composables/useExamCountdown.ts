import { ref, computed, watch, onUnmounted } from 'vue'

/**
 * 考试倒计时（自助实训考试模式）：active() 为真时启动倒计时，归零调用 onTimeout（自动交卷），仅触发一次。
 * 返回 remainText（MM:SS）+ remain（秒）供工作区任务条显示。非考试模式不计时。
 * @param active 是否处于"考试进行中"（一般 = mode==='EXAM' && 未判分）
 * @param onTimeout 归零回调（一般 = 自动提交判分）
 * @param minutes 时长（分钟），缺省 45
 */
export function useExamCountdown(active: () => boolean, onTimeout: () => void, minutes = 45) {
  const total = (minutes && minutes > 0 ? minutes : 45) * 60
  const remain = ref(total)
  let timer: number | undefined
  let fired = false

  function stop() { if (timer) { clearInterval(timer); timer = undefined } }
  function start() {
    stop(); fired = false
    timer = window.setInterval(() => {
      if (!active()) return
      remain.value--
      if (remain.value <= 0 && !fired) { fired = true; stop(); onTimeout() }
    }, 1000)
  }

  if (active()) start()
  watch(active, (a) => { if (a) start(); else stop() })
  onUnmounted(stop)

  const remainText = computed(() => {
    const r = Math.max(0, remain.value)
    const m = Math.floor(r / 60), s = r % 60
    return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
  })
  return { remain, remainText }
}
