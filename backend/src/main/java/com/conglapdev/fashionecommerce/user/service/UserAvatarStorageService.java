package com.conglapdev.fashionecommerce.user.service;

import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

@Service
public class UserAvatarStorageService {
    private static final Logger log = LoggerFactory.getLogger(UserAvatarStorageService.class);

    public record StoredAvatar(String url, String publicId) {}

    public enum ImageFormat {
        JPEG, PNG, WEBP
    }

    private static final long MAX_AVATAR_BYTES = 5 * 1024 * 1024; // 5 MB
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "image/jpeg", "image/jpg", "image/png", "image/webp"
    );

    private final String cloudName;
    private final String apiKey;
    private final String apiSecret;
    private final String folder;
    private final RestClient http;

    public UserAvatarStorageService(
            @Value("${app.cloudinary.cloud-name:}") String cloudName,
            @Value("${app.cloudinary.api-key:}") String apiKey,
            @Value("${app.cloudinary.api-secret:}") String apiSecret,
            @Value("${app.cloudinary.avatar-folder:hcl-fashion/avatars}") String folder,
            RestClient.Builder builder) {
        this.cloudName = cloudName;
        this.apiKey = apiKey;
        this.apiSecret = apiSecret;
        this.folder = folder;
        this.http = builder.build();
    }

    public void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new AppException(HttpStatus.BAD_REQUEST, "INVALID_AVATAR_IMAGE", "Vui lòng chọn file ảnh hợp lệ");
        }
        if (file.getSize() > MAX_AVATAR_BYTES) {
            throw new AppException(HttpStatus.BAD_REQUEST, "AVATAR_IMAGE_TOO_LARGE", "Kích thước ảnh đại diện tối đa là 5 MB");
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MIME_TYPES.contains(contentType.trim().toLowerCase())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "INVALID_AVATAR_IMAGE", "Chỉ chấp nhận định dạng ảnh JPEG, PNG hoặc WebP");
        }

        // Read at least 12 bytes to inspect signature
        byte[] header = new byte[12];
        int read;
        try (InputStream is = file.getInputStream()) {
            read = is.readNBytes(header, 0, 12);
        } catch (IOException e) {
            throw new AppException(HttpStatus.BAD_REQUEST, "INVALID_AVATAR_IMAGE", "Không thể đọc nội dung file ảnh");
        }

        ImageFormat detected = detectFormat(header, read);
        if (detected == null) {
            throw new AppException(HttpStatus.BAD_REQUEST, "INVALID_AVATAR_IMAGE", "Nội dung file không phải định dạng ảnh JPEG, PNG hoặc WebP hợp lệ");
        }

        // Verify compatibility with MIME type
        String mime = contentType.trim().toLowerCase();
        boolean mimeMatches = switch (detected) {
            case JPEG -> mime.equals("image/jpeg") || mime.equals("image/jpg");
            case PNG -> mime.equals("image/png");
            case WEBP -> mime.equals("image/webp");
        };
        if (!mimeMatches) {
            throw new AppException(HttpStatus.BAD_REQUEST, "INVALID_AVATAR_IMAGE", "Loại MIME type và nội dung thực tế của file không khớp nhau");
        }

        // Verify compatibility with file extension
        String filename = file.getOriginalFilename();
        if (filename != null) {
            String lower = filename.trim().toLowerCase();
            if (lower.endsWith(".svg")) {
                throw new AppException(HttpStatus.BAD_REQUEST, "INVALID_AVATAR_IMAGE", "Không chấp nhận định dạng ảnh SVG cho avatar");
            }
            boolean extMatches = switch (detected) {
                case JPEG -> lower.endsWith(".jpg") || lower.endsWith(".jpeg");
                case PNG -> lower.endsWith(".png");
                case WEBP -> lower.endsWith(".webp");
            };
            if (!extMatches) {
                throw new AppException(HttpStatus.BAD_REQUEST, "INVALID_AVATAR_IMAGE", "Phần mở rộng file không khớp với định dạng ảnh");
            }
        }
    }

    public ImageFormat detectFormat(byte[] h, int len) {
        // JPEG: FF D8 FF
        if (len >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF) {
            return ImageFormat.JPEG;
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (len >= 8 && (h[0] & 0xFF) == 0x89 && h[1] == 0x50 && h[2] == 0x4E && h[3] == 0x47
                && h[4] == 0x0D && h[5] == 0x0A && h[6] == 0x1A && h[7] == 0x0A) {
            return ImageFormat.PNG;
        }
        // WebP: bytes 0-3: 'RIFF', bytes 8-11: 'WEBP'
        if (len >= 12 && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P') {
            return ImageFormat.WEBP;
        }
        return null;
    }

    public StoredAvatar upload(MultipartFile file) {
        validate(file);
        configured();

        long timestamp = Instant.now().getEpochSecond();
        String publicId = folder + "/" + UUID.randomUUID();
        var body = new LinkedMultiValueMap<String, Object>();
        body.add("file", resource(file));
        body.add("api_key", apiKey);
        body.add("timestamp", String.valueOf(timestamp));
        body.add("public_id", publicId);
        body.add("signature", sign("public_id=" + publicId + "&timestamp=" + timestamp));

        try {
            Map<?, ?> response = http.post()
                    .uri(endpoint("upload"))
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            if (response == null || !response.containsKey("secure_url")) {
                throw new AppException(HttpStatus.BAD_GATEWAY, "AVATAR_UPLOAD_FAILED", "Tải ảnh lên Cloudinary không thành công");
            }
            return new StoredAvatar(
                    String.valueOf(response.get("secure_url")),
                    String.valueOf(response.get("public_id"))
            );
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            throw new AppException(HttpStatus.BAD_GATEWAY, "AVATAR_UPLOAD_FAILED", "Lỗi kết nối khi tải ảnh lên Cloudinary");
        }
    }

    public void delete(String publicId) {
        if (publicId == null || publicId.isBlank()) return;

        try {
            configured();
            long timestamp = Instant.now().getEpochSecond();
            var body = new LinkedMultiValueMap<String, Object>();
            body.add("api_key", apiKey);
            body.add("timestamp", String.valueOf(timestamp));
            body.add("public_id", publicId);
            body.add("signature", sign("public_id=" + publicId + "&timestamp=" + timestamp));
            http.post()
                    .uri(endpoint("destroy"))
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Successfully deleted Cloudinary avatar asset [publicId={}]", publicId);
        } catch (Exception e) {
            log.warn("Failed to delete Cloudinary asset [publicId={}]: {}", publicId, e.getMessage());
        }
    }

    private String endpoint(String action) {
        return "https://api.cloudinary.com/v1_1/" + cloudName + "/image/" + action;
    }

    private String sign(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-1").digest((value + apiSecret).getBytes(StandardCharsets.UTF_8))
            );
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private ByteArrayResource resource(MultipartFile file) {
        try {
            return new ByteArrayResource(file.getBytes()) {
                @Override
                public String getFilename() {
                    return file.getOriginalFilename() == null ? "avatar.jpg" : file.getOriginalFilename();
                }
            };
        } catch (Exception e) {
            throw new AppException(HttpStatus.BAD_REQUEST, "INVALID_AVATAR_IMAGE", "Không thể đọc dữ liệu ảnh");
        }
    }

    private void configured() {
        if (cloudName == null || cloudName.isBlank() || apiKey == null || apiKey.isBlank() || apiSecret == null || apiSecret.isBlank()) {
            throw new AppException(HttpStatus.SERVICE_UNAVAILABLE, "CLOUDINARY_NOT_CONFIGURED", "Dịch vụ lưu trữ ảnh Cloudinary chưa được cấu hình");
        }
    }
}
