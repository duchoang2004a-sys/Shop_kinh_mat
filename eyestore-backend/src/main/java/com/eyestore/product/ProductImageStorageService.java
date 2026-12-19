package com.eyestore.product;

import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import com.eyestore.config.AppProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class ProductImageStorageService {
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final Map<String, String> CONTENT_TYPE_TO_EXT = Map.of(
            "image/jpeg", "jpg",
            "image/jpg", "jpg",
            "image/png", "png",
            "image/webp", "webp"
    );

    private final AppProperties properties;

    public ProductImageStorageService(AppProperties properties) {
        this.properties = properties;
    }

    public record StoredImage(String url, String fileName, String contentType, long sizeBytes) {}

    public StoredImage store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Vui lòng chọn tệp ảnh hợp lệ để tải lên.");
        }
        long maxBytes = properties.getStorage().getMaxImageBytes();
        if (file.getSize() > maxBytes) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Dung lượng ảnh vượt quá giới hạn tối đa " + (maxBytes / (1024 * 1024)) + "MB.");
        }

        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename().trim() : "";
        String contentType = file.getContentType() != null ? file.getContentType().toLowerCase(Locale.ROOT).trim() : "";

        String ext = extractExtension(originalName);
        if (ext == null || !ALLOWED_EXTENSIONS.contains(ext)) {
            ext = CONTENT_TYPE_TO_EXT.get(contentType);
        }
        if (ext == null || !ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Chỉ hỗ trợ định dạng ảnh JPG, JPEG, PNG hoặc WEBP.");
        }
        if (!contentType.isEmpty() && !contentType.startsWith("image/")) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Tệp tải lên không phải định dạng hình ảnh hợp lệ.");
        }

        String safeFileName = "prod_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12) + "." + ext;
        Path productsDir = Paths.get(properties.getStorage().getUploadDir(), "products").toAbsolutePath().normalize();
        Path target = productsDir.resolve(safeFileName).normalize();
        if (!target.startsWith(productsDir)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR,
                    "Tên tệp ảnh không hợp lệ.");
        }

        try {
            Files.createDirectories(productsDir);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_ERROR,
                    "Không thể lưu tệp ảnh lên máy chủ: " + e.getMessage());
        }

        String resolvedContentType = !contentType.isEmpty() ? contentType : ("image/" + ("jpg".equals(ext) ? "jpeg" : ext));
        return new StoredImage("/uploads/products/" + safeFileName, safeFileName, resolvedContentType, file.getSize());
    }

    private static String extractExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) return null;
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT).trim();
    }
}
