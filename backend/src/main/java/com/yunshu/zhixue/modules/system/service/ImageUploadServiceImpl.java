package com.yunshu.zhixue.modules.system.service;

import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.modules.system.dto.ImageUploadResponse;
import com.yunshu.zhixue.support.storage.StorageService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.Locale;

/**
 * 图片上传（A-F01）：JPG/PNG、≤5MB、宽高 ≤1024×1024 的软校验，服务端不裁剪。
 */
@Service
public class ImageUploadServiceImpl implements ImageUploadService {

    private static final long MAX_SIZE = 5L * 1024 * 1024;
    private static final int MAX_DIMENSION = 1024;

    private final StorageService storageService;

    public ImageUploadServiceImpl(StorageService storageService) {
        this.storageService = storageService;
    }

    @Override
    public ImageUploadResponse upload(MultipartFile file) {
        return upload(file, "image");
    }

    @Override
    public ImageUploadResponse upload(MultipartFile file, String category) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.FILE_INVALID, "请选择图片文件");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BizException(ErrorCode.FILE_INVALID, "图片大小不能超过 5MB");
        }

        ImageType imageType = detectImageType(file);
        validateExtension(file.getOriginalFilename(), imageType);
        validateDimension(file);

        return new ImageUploadResponse(storageService.upload(file, category));
    }

    private static ImageType detectImageType(MultipartFile file) {
        byte[] header = new byte[8];
        try (InputStream inputStream = file.getInputStream()) {
            int read = inputStream.read(header);
            if (read >= 8
                    && (header[0] & 0xFF) == 0x89 && header[1] == 0x50 && header[2] == 0x4E && header[3] == 0x47) {
                return ImageType.PNG;
            }
            if (read >= 3 && (header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF) {
                return ImageType.JPEG;
            }
        } catch (IOException ex) {
            throw new BizException(ErrorCode.FILE_INVALID, "图片读取失败");
        }
        throw new BizException(ErrorCode.FILE_INVALID, "仅支持 JPG/PNG 图片");
    }

    private static void validateExtension(String filename, ImageType imageType) {
        String lower = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        boolean matched = switch (imageType) {
            case PNG -> lower.endsWith(".png");
            case JPEG -> lower.endsWith(".jpg") || lower.endsWith(".jpeg");
        };
        if (!matched) {
            throw new BizException(ErrorCode.FILE_INVALID, "图片扩展名与文件内容不一致");
        }
    }

    private static void validateDimension(MultipartFile file) {
        try (ImageInputStream imageInput = ImageIO.createImageInputStream(file.getInputStream())) {
            if (imageInput == null) {
                throw new BizException(ErrorCode.FILE_INVALID, "图片读取失败");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) {
                throw new BizException(ErrorCode.FILE_INVALID, "图片格式不受支持");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(imageInput, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width > MAX_DIMENSION || height > MAX_DIMENSION) {
                    throw new BizException(ErrorCode.FILE_INVALID, "图片宽高不能超过 1024×1024");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException ex) {
            throw new BizException(ErrorCode.FILE_INVALID, "图片读取失败");
        }
    }

    private enum ImageType {
        PNG, JPEG
    }
}
