// S9c 整班并发压测 —— k6 吞吐/延迟基准脚本（给运维打活实例用，非 CI）。
// 并发"正确性"由后端 ClassConcurrencyIT（Testcontainers）覆盖；本脚本出真实吞吐/延迟/错误率数字。
//
// 运行：
//   k6 run -e BASE=http://localhost:8888 -e USER=student -e PASS=finlab123 \
//          -e VUS=30 -e DURATION=2m deploy/loadtest/class-closure.k6.js
//
// 模拟"整班"在线：每个 VU 登录 → 拉本人任务列表 → 读账簿报表（读路径为主，贴近上课高峰只读压力）。
// ★写路径（建账/记账/提交判分）需为每个并发账号预置独立学生与账套，否则会互相串账/锁冲突——
//   见 README「扩展到写路径」。默认只压只读闭环，安全可重复。

import http from 'k6/http'
import { check, sleep } from 'k6'
import { Trend, Rate } from 'k6/metrics'

const BASE = __ENV.BASE || 'http://localhost:8888'
const USER = __ENV.USER || 'student'
const PASS = __ENV.PASS || 'finlab123'

const loginTrend = new Trend('login_ms', true)
const reportTrend = new Trend('report_ms', true)
const bizErrors = new Rate('biz_errors')

export const options = {
  scenarios: {
    whole_class: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '20s', target: Number(__ENV.VUS || 30) },   // 爬坡到整班规模
        { duration: __ENV.DURATION || '2m', target: Number(__ENV.VUS || 30) }, // 维持
        { duration: '15s', target: 0 },                          // 收尾
      ],
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],     // HTTP 错误率 < 1%
    'login_ms': ['p(95)<800'],          // 登录 p95 < 800ms
    'report_ms': ['p(95)<1000'],        // 报表读 p95 < 1s
    'biz_errors': ['rate<0.01'],        // 业务错误率 < 1%
  },
}

function authHeaders(token) {
  return { headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' } }
}

export default function () {
  // 1) 登录取 JWT
  const loginRes = http.post(`${BASE}/api/auth/login`,
    JSON.stringify({ username: USER, password: PASS }),
    { headers: { 'Content-Type': 'application/json' } })
  loginTrend.add(loginRes.timings.duration)
  const okLogin = check(loginRes, { '登录 200': (r) => r.status === 200 })
  bizErrors.add(!okLogin)
  if (!okLogin) { sleep(1); return }
  const token = loginRes.json('token')

  // 2) 拉本人任务列表
  const tasksRes = http.get(`${BASE}/api/training/student-tasks`, authHeaders(token))
  check(tasksRes, { '任务列表 200': (r) => r.status === 200 })

  // 3) 读账簿报表（取列表里第一个已建账套；无则跳过，只计登录压力）
  const tasks = tasksRes.status === 200 ? tasksRes.json() : []
  const withSet = (tasks || []).find((t) => t.accountSetId)
  if (withSet) {
    const period = withSet.period || '2026-03'
    const rep = http.get(
      `${BASE}/api/account-sets/${withSet.accountSetId}/reports/trial-balance?period=${period}`,
      authHeaders(token))
    reportTrend.add(rep.timings.duration)
    bizErrors.add(!check(rep, { '科目余额表 200': (r) => r.status === 200 }))
  }

  sleep(Math.random() * 2 + 1)  // 思考时间 1-3s，贴近真实操作节奏
}
