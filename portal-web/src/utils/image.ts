/**
 * 头像前端处理（P-M05 / D-Y4）：服务端仅软校验（JPG/PNG 魔数 + ≤5MB + ≤1024×1024），
 * 「自动裁剪为 200×200」由前端 canvas 居中裁剪压缩后上传。
 */

const AVATAR_SIZE = 200
const MAX_SOURCE_SIZE = 5 * 1024 * 1024
const MAX_SOURCE_DIMENSION = 1024

export async function cropAvatar(file: File): Promise<Blob> {
  if (!/^image\/(jpeg|png)$/.test(file.type)) {
    throw new Error('头像仅支持 JPG、PNG 格式')
  }
  if (file.size > MAX_SOURCE_SIZE) {
    throw new Error('头像大小不能超过 5MB')
  }

  const image = await loadImage(file)
  if (image.width > MAX_SOURCE_DIMENSION || image.height > MAX_SOURCE_DIMENSION) {
    throw new Error('头像宽高不能超过 1024×1024')
  }

  // 居中裁剪最大正方形后缩放到 200×200
  const side = Math.min(image.width, image.height)
  const sx = (image.width - side) / 2
  const sy = (image.height - side) / 2

  const canvas = document.createElement('canvas')
  canvas.width = AVATAR_SIZE
  canvas.height = AVATAR_SIZE
  const context = canvas.getContext('2d')
  if (!context) {
    throw new Error('当前浏览器不支持图片处理')
  }
  context.drawImage(image, sx, sy, side, side, 0, 0, AVATAR_SIZE, AVATAR_SIZE)

  const isPng = file.type === 'image/png'
  const blob = await new Promise<Blob | null>((resolve) =>
    canvas.toBlob(resolve, isPng ? 'image/png' : 'image/jpeg', 0.9)
  )
  if (!blob) {
    throw new Error('头像处理失败，请换一张图片')
  }
  return blob
}

function loadImage(file: File): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file)
    const image = new Image()
    image.onload = () => {
      URL.revokeObjectURL(url)
      resolve(image)
    }
    image.onerror = () => {
      URL.revokeObjectURL(url)
      reject(new Error('头像读取失败，请换一张图片'))
    }
    image.src = url
  })
}
