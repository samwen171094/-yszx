import { http } from './request'
import { useUserStore } from '@/store/user'
import type {
  GradeEvent,
  InterviewConfig,
  InterviewFinishResult,
  InterviewRecordItem,
  InterviewReport,
  InterviewStartResult,
  InterviewStats
} from '@/types/interview'

export interface InterviewRecordPage {
  list: InterviewRecordItem[]
  total: number
  page: number
  pageSize: number
}

/** P-I01 面试配置 */
export function getInterviewConfig() {
  return http.get<InterviewConfig>('/interview/config')
}

/** P-I02 发起面试（扣当日配额） */
export function startInterview(payload: { subjectId: number; difficulty: number; count: number }) {
  return http.post<InterviewStartResult>('/interview/sessions', payload)
}

/**
 * P-I03 逐题评分（SSE 事件流：status → token → grade）。
 * EventSource 不支持 POST，用 fetch 流式解析；事件通过回调分发。
 */
export async function streamGrade(
  sessionId: string,
  answers: { order: number; studentAnswer: string; durationSeconds?: number }[],
  handlers: {
    onStatus?: (order: number, status: string) => void
    onToken?: (order: number, text: string) => void
    onGrade?: (grade: GradeEvent) => void
    onError?: (code: number, message: string) => void
  }
): Promise<void> {
  const userStore = useUserStore()
  const response = await fetch(`/api/portal/v1/interview/sessions/${sessionId}/answers`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${userStore.token}`
    },
    body: JSON.stringify({ answers })
  })
  if (!response.ok || !response.body) {
    throw new Error('评分服务连接失败')
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  for (;;) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    const frames = buffer.split('\n\n')
    buffer = frames.pop() ?? ''
    for (const frame of frames) {
      const name = /^event:\s*(.+)$/m.exec(frame)?.[1]
      const dataText = /^data:\s*([\s\S]+)$/m.exec(frame)?.[1]
      if (!name || !dataText) continue
      let data: Record<string, unknown>
      try {
        data = JSON.parse(dataText)
      } catch {
        continue
      }
      const order = Number(data.order ?? 0)
      if (name === 'status') {
        handlers.onStatus?.(order, String(data.status ?? ''))
      } else if (name === 'token') {
        handlers.onToken?.(order, String(data.text ?? ''))
      } else if (name === 'grade') {
        handlers.onGrade?.({
          order,
          score: Number(data.score ?? 0),
          feedback: String(data.feedback ?? ''),
          degraded: Boolean(data.degraded),
          referencePoints: (data.referencePoints as string[]) ?? []
        })
      } else if (name === 'error') {
        handlers.onError?.(Number(data.code ?? 20010), String(data.message ?? 'AI 评分暂不可用'))
      }
    }
  }
}

/** P-I04 结束面试（生成报告并落库） */
export function finishInterview(
  sessionId: string,
  answers: { order: number; studentAnswer: string | null; durationSeconds?: number }[]
) {
  return http.post<InterviewFinishResult>(`/interview/sessions/${sessionId}/finish`, { answers })
}

/** P-I05 报告详情 */
export function getInterviewReport(reportId: number) {
  return http.get<InterviewReport>(`/interview/reports/${reportId}`)
}

/** P-I06 重新生成报告 */
export function regenerateInterviewReport(reportId: number) {
  return http.post<InterviewReport>(`/interview/reports/${reportId}/regenerate`)
}

/** P-I07 面试记录 */
export function listInterviewRecords(page = 1, pageSize = 10) {
  return http.get<InterviewRecordPage>('/interview/records', { params: { page, pageSize } })
}

/** P-I08 面试统计 */
export function getInterviewStats() {
  return http.get<InterviewStats>('/interview/records/stats')
}
