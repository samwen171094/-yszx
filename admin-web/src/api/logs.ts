import { http } from './request'
import { downloadFile } from '@/utils/download'
import type { PageResult } from '@/types/api'
import type { LogQueryParams, OperationLogItem } from '@/types/system'

export function fetchLogs(params: LogQueryParams) {
  return http.get<PageResult<OperationLogItem>>('/logs', { params })
}

export function fetchLogDetail(id: number) {
  return http.get<OperationLogItem>(`/logs/${id}`)
}

export function clearLogs() {
  return http.delete<void>('/logs')
}

export function exportLogs(params: Omit<LogQueryParams, 'page' | 'pageSize'>) {
  const timestamp = formatTimestamp(new Date())
  return downloadFile('/logs/export', params, `操作日志_${timestamp}.csv`)
}

function formatTimestamp(date: Date): string {
  const pad = (value: number) => String(value).padStart(2, '0')
  return [
    date.getFullYear(),
    pad(date.getMonth() + 1),
    pad(date.getDate()),
    pad(date.getHours()),
    pad(date.getMinutes()),
    pad(date.getSeconds())
  ].join('')
}
