/**
 * 后端时间以 UTC 存储（LocalDateTime，无时区后缀），展示统一转为 Asia/Shanghai。
 * 若后端返回已带时区（Z / +08:00），则直接使用，避免二次转换。
 */
export function formatDateTime(value?: string | null): string {
  if (!value) {
    return '-'
  }
  const hasZone = /([zZ]|[+-]\d{2}:?\d{2})$/.test(value)
  const normalized = hasZone
    ? value
    : `${value.replace(' ', 'T')}Z`
  const date = new Date(normalized)
  if (Number.isNaN(date.getTime())) {
    return value
  }
  return new Intl.DateTimeFormat('zh-CN', {
    timeZone: 'Asia/Shanghai',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false
  })
    .format(date)
    .replace(/\//g, '-')
}

export function statusText(status: number): string {
  return status === 1 ? '已启用' : '已禁用'
}
