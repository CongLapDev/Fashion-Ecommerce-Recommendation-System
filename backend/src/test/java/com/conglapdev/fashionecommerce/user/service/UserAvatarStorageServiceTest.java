package com.conglapdev.fashionecommerce.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.conglapdev.fashionecommerce.shared.exception.AppException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.client.RestClient;

class UserAvatarStorageServiceTest {

    private UserAvatarStorageService service;

    private static final byte[] VALID_JPEG_BYTES = new byte[] {
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0,
            0x00, 0x10, 0x4A, 0x46, 0x49, 0x46, 0x00, 0x01
    };

    private static final byte[] VALID_PNG_BYTES = new byte[] {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D
    };

    // Standard WebP: RIFF (bytes 0-3), 4 bytes size, WEBP (bytes 8-11)
    private static final byte[] VALID_WEBP_BYTES = new byte[] {
            'R', 'I', 'F', 'F',
            0x24, 0x00, 0x00, 0x00,
            'W', 'E', 'B', 'P',
            'V', 'P', '8', ' '
    };

    // RIFF WAV audio: RIFF (bytes 0-3), 4 bytes size, WAVE (bytes 8-11) - NOT a WebP image
    private static final byte[] RIFF_WAV_BYTES = new byte[] {
            'R', 'I', 'F', 'F',
            0x24, 0x00, 0x00, 0x00,
            'W', 'A', 'V', 'E',
            'f', 'm', 't', ' '
    };

    // Executable Windows PE file disguised as image
    private static final byte[] EXECUTABLE_BYTES = new byte[] {
            'M', 'Z', (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00,
            0x04, 0x00, 0x00, 0x00
    };

    @BeforeEach
    void setUp() {
        service = new UserAvatarStorageService("test-cloud", "key", "secret", "folder", RestClient.builder());
    }

    @Test
    @DisplayName("JPEG hợp lệ được chấp nhận")
    void validJpegAccepted() {
        MockMultipartFile file = new MockMultipartFile("file", "avatar.jpg", "image/jpeg", VALID_JPEG_BYTES);
        service.validate(file);
    }

    @Test
    @DisplayName("PNG hợp lệ được chấp nhận")
    void validPngAccepted() {
        MockMultipartFile file = new MockMultipartFile("file", "avatar.png", "image/png", VALID_PNG_BYTES);
        service.validate(file);
    }

    @Test
    @DisplayName("WebP chuẩn 12-byte (RIFF....WEBP) được chấp nhận")
    void validWebpAccepted() {
        MockMultipartFile file = new MockMultipartFile("file", "avatar.webp", "image/webp", VALID_WEBP_BYTES);
        service.validate(file);
    }

    @Test
    @DisplayName("File .webp chỉ có RIFF nhưng thiếu WEBP bị từ chối")
    void riffNonWebpRejected() {
        MockMultipartFile file = new MockMultipartFile("file", "sound.webp", "image/webp", RIFF_WAV_BYTES);
        assertThatThrownBy(() -> service.validate(file))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Nội dung file không phải định dạng ảnh JPEG, PNG hoặc WebP hợp lệ");
    }

    @Test
    @DisplayName("File WebP bị cắt ngắn dưới 12 byte bị từ chối")
    void truncatedWebpRejected() {
        byte[] shortBytes = new byte[] { 'R', 'I', 'F', 'F', 0x01, 0x02 };
        MockMultipartFile file = new MockMultipartFile("file", "test.webp", "image/webp", shortBytes);
        assertThatThrownBy(() -> service.validate(file))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Nội dung file không phải định dạng ảnh JPEG, PNG hoặc WebP hợp lệ");
    }

    @Test
    @DisplayName("File executable MZ đổi đuôi .jpg bị từ chối")
    void executableDisguisedAsJpgRejected() {
        MockMultipartFile file = new MockMultipartFile("file", "virus.jpg", "image/jpeg", EXECUTABLE_BYTES);
        assertThatThrownBy(() -> service.validate(file))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Nội dung file không phải định dạng ảnh JPEG, PNG hoặc WebP hợp lệ");
    }

    @Test
    @DisplayName("MIME, extension và magic bytes không khớp bị từ chối")
    void mismatchedFormatRejected() {
        // PNG bytes but given .jpg extension and image/jpeg Content-Type
        MockMultipartFile file = new MockMultipartFile("file", "fake.jpg", "image/jpeg", VALID_PNG_BYTES);
        assertThatThrownBy(() -> service.validate(file))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Loại MIME type và nội dung thực tế của file không khớp nhau");
    }

    @Test
    @DisplayName("Extension không khớp với magic bytes bị từ chối")
    void mismatchedExtensionRejected() {
        // JPEG bytes but with .png extension
        MockMultipartFile file = new MockMultipartFile("file", "test.png", "image/png", VALID_JPEG_BYTES);
        assertThatThrownBy(() -> service.validate(file))
                .isInstanceOf(AppException.class);
    }

    @Test
    @DisplayName("SVG bị từ chối")
    void svgRejected() {
        byte[] svgBytes = "<svg xmlns='http://www.w3.org/2000/svg'><circle/></svg>".getBytes();
        MockMultipartFile file = new MockMultipartFile("file", "image.svg", "image/svg+xml", svgBytes);
        assertThatThrownBy(() -> service.validate(file))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Chỉ chấp nhận định dạng ảnh JPEG, PNG hoặc WebP");
    }

    @Test
    @DisplayName("File rỗng bị từ chối")
    void emptyFileRejected() {
        MockMultipartFile file = new MockMultipartFile("file", "empty.jpg", "image/jpeg", new byte[0]);
        assertThatThrownBy(() -> service.validate(file))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Vui lòng chọn file ảnh hợp lệ");
    }

    @Test
    @DisplayName("File lớn hơn 5MB bị từ chối")
    void oversizedFileRejected() {
        byte[] largeBytes = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(VALID_JPEG_BYTES, 0, largeBytes, 0, VALID_JPEG_BYTES.length);
        MockMultipartFile file = new MockMultipartFile("file", "large.jpg", "image/jpeg", largeBytes);
        assertThatThrownBy(() -> service.validate(file))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Kích thước ảnh đại diện tối đa là 5 MB");
    }

    @Test
    @DisplayName("Cleanup sau commit không ném lỗi khi Cloudinary chưa được cấu hình")
    void deleteWithoutConfigurationIsBestEffort() {
        UserAvatarStorageService unconfigured = new UserAvatarStorageService("", "", "", "folder", RestClient.builder());

        assertThatCode(() -> unconfigured.delete("hcl-fashion/avatars/orphan"))
                .doesNotThrowAnyException();
    }
}
