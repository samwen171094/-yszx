import type { AxiosResponse } from 'axios'
import service from '@/api/request'

/**
 * 带鉴权下载文件：响应头优先解析 RFC 5987 filename*，其次 filename，最后使用兜底文件名。
 */
export async function downloadFile(
  url: string,
  params: Record<string, unknown>,
  fallbackName: string
): Promise<void> {
  const response = (await service.get(url, {
    params,
    responseType: 'blob'
  })) as unknown as AxiosResponse<Blob>

  const disposition = response.headers['content-disposition'] as string | undefined
  const filename = parseFilename(disposition) || fallbackName

  const blobUrl = URL.createObjectURL(response.data)
  const link = document.createElement('a')
  link.href = blobUrl
  link.download = filename
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(blobUrl)
}

function parseFilename(disposition?: string): string | null {
  if (!disposition) {
    return null
  }
  // 优先 filename*=UTF-8''...（RFC 5987）
  const extended = /filename\*\s*=\s*UTF-8''([^;]+)/i.exec(disposition)
  if (extended?.[1]) {
    try {
      return decodeURIComponent(extended[1].trim())
    } catch {
      return extended[1].trim()
    }
  }
  const plain = /filename\s*=\s*"?([^";]+)"?/i.exec(disposition)
  return plain?.[1]?.trim() ?? null
}
