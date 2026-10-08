package com.conglapdev.fashionecommerce.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.user.entity.Role;
import com.conglapdev.fashionecommerce.user.entity.User;
import com.conglapdev.fashionecommerce.user.repository.RoleRepository;
import com.conglapdev.fashionecommerce.user.repository.UserRepository;
import com.conglapdev.fashionecommerce.user.service.UserAvatarStorageService;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
class UserAvatarIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @MockitoBean UserAvatarStorageService avatarStorage;

    private User testUser;

    // Standard valid magic bytes for JPEG (FF D8 FF E0 ...)
    private static final byte[] VALID_JPEG_BYTES = new byte[] {
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0,
            0x00, 0x10, 0x4A, 0x46, 0x49, 0x46
    };

    @BeforeEach
    void setUp() {
        users.deleteAll();
        Role customerRole = roles.findByName("ROLE_CUSTOMER").orElseGet(() -> roles.save(new Role("ROLE_CUSTOMER")));
        testUser = users.save(new User("avatar.user@example.com", "avataruser", "hashed", "Nguyen Van Avatar", customerRole));
        testUser.verifyEmail();
        testUser = users.save(testUser);
    }

    @Test
    @DisplayName("Upload avatar hợp lệ thành công và cập nhật user")
    void uploadAvatarSuccess() throws Exception {
        when(avatarStorage.upload(any())).thenReturn(new UserAvatarStorageService.StoredAvatar("https://cdn.example.com/avatar1.jpg", "hcl-fashion/avatars/pub1"));

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "avatar.jpg",
                "image/jpeg",
                VALID_JPEG_BYTES
        );

        mvc.perform(multipart("/v1/users/me/avatar")
                        .file(file)
                        .with(jwt().jwt(j -> j.subject(testUser.getId().toString())).authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.avatarUrl").value("https://cdn.example.com/avatar1.jpg"));

        User reloaded = users.findById(testUser.getId()).orElseThrow();
        assertThat(reloaded.getAvatarUrl()).isEqualTo("https://cdn.example.com/avatar1.jpg");
        assertThat(reloaded.getAvatarPublicId()).isEqualTo("hcl-fashion/avatars/pub1");
    }

    @Test
    @DisplayName("Thay thế avatar cũ xóa asset cũ trên Cloudinary sau khi lưu thành công")
    void replaceAvatarDeletesOldCloudinaryAsset() throws Exception {
        testUser.setAvatar("https://cdn.example.com/old.jpg", "hcl-fashion/avatars/old_pub_id");
        users.save(testUser);

        when(avatarStorage.upload(any())).thenReturn(new UserAvatarStorageService.StoredAvatar("https://cdn.example.com/new.jpg", "hcl-fashion/avatars/new_pub_id"));

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "new.png",
                "image/png",
                new byte[] { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A }
        );

        mvc.perform(multipart("/v1/users/me/avatar")
                        .file(file)
                        .with(jwt().jwt(j -> j.subject(testUser.getId().toString())).authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isOk());

        verify(avatarStorage).delete("hcl-fashion/avatars/old_pub_id");
    }

    @Test
    @DisplayName("Xóa avatar có avatar_public_id sẽ gọi Cloudinary và cập nhật null")
    void deleteAvatarDeletesCloudinaryAsset() throws Exception {
        testUser.setAvatar("https://cdn.example.com/avatar.jpg", "hcl-fashion/avatars/user_pub_id");
        users.save(testUser);

        mvc.perform(delete("/v1/users/me/avatar")
                        .with(jwt().jwt(j -> j.subject(testUser.getId().toString())).authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatarUrl").doesNotExist());

        verify(avatarStorage).delete("hcl-fashion/avatars/user_pub_id");
        User reloaded = users.findById(testUser.getId()).orElseThrow();
        assertThat(reloaded.getAvatarUrl()).isNull();
        assertThat(reloaded.getAvatarPublicId()).isNull();
    }

    @Test
    @DisplayName("Xóa avatar là idempotent khi người dùng không có avatar")
    void deleteAvatarIdempotentWhenNoAvatar() throws Exception {
        testUser.clearAvatar();
        users.save(testUser);

        mvc.perform(delete("/v1/users/me/avatar")
                        .with(jwt().jwt(j -> j.subject(testUser.getId().toString())).authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isOk());

        verify(avatarStorage, never()).delete(any());
    }

    @Test
    @DisplayName("External/Google avatar không có avatar_public_id sẽ không xóa nhầm trên Cloudinary khi delete")
    void deleteExternalAvatarDoesNotCallCloudinary() throws Exception {
        testUser.useAvatarIfMissing("https://lh3.googleusercontent.com/a/external-avatar");
        users.save(testUser);

        mvc.perform(delete("/v1/users/me/avatar")
                        .with(jwt().jwt(j -> j.subject(testUser.getId().toString())).authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isOk());

        verify(avatarStorage, never()).delete(any());
        User reloaded = users.findById(testUser.getId()).orElseThrow();
        assertThat(reloaded.getAvatarUrl()).isNull();
    }

    @Test
    @DisplayName("Upload avatar không có JWT trả về 401 Unauthorized")
    void uploadAvatarWithoutAuthReturns401() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "avatar.jpg", "image/jpeg", VALID_JPEG_BYTES
        );

        mvc.perform(multipart("/v1/users/me/avatar").file(file))
                .andExpect(status().isUnauthorized());
    }
}
