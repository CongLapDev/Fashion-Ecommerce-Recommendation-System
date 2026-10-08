package com.conglapdev.fashionecommerce.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.user.dto.UpdateProfileRequest;
import com.conglapdev.fashionecommerce.user.entity.Role;
import com.conglapdev.fashionecommerce.user.entity.User;
import com.conglapdev.fashionecommerce.user.repository.RoleRepository;
import com.conglapdev.fashionecommerce.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
class UserServiceAvatarTransactionTest {

    @Autowired UserService userService;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired PlatformTransactionManager transactionManager;

    @MockitoBean UserAvatarStorageService avatarStorage;

    private User testUser;
    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() {
        transactionTemplate = new TransactionTemplate(transactionManager);
        users.deleteAll();
        Role role = roles.findByName("ROLE_CUSTOMER").orElseGet(() -> roles.save(new Role("ROLE_CUSTOMER")));
        testUser = users.save(new User("tx.user@example.com", "txuser", "hash", "Nguyen Van TX", role));
        testUser.verifyEmail();
        testUser = users.save(testUser);
        reset(avatarStorage);
    }

    @Test
    @DisplayName("Commit thành công -> asset cũ chỉ bị xóa sau commit")
    void commitDeletesOldAssetAfterCommit() {
        testUser.setAvatar("https://cdn.example.com/old.jpg", "hcl-fashion/avatars/old_pub_id");
        users.save(testUser);

        when(avatarStorage.upload(any())).thenReturn(
                new UserAvatarStorageService.StoredAvatar("https://cdn.example.com/new.jpg", "hcl-fashion/avatars/new_pub_id")
        );

        MockMultipartFile file = new MockMultipartFile("file", "new.jpg", "image/jpeg", new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF });

        transactionTemplate.execute(status -> {
            userService.uploadAvatar(testUser.getId(), file);
            // Inside transaction before commit: old asset MUST NOT be deleted yet!
            verify(avatarStorage, never()).delete("hcl-fashion/avatars/old_pub_id");
            return null;
        });

        // After transaction commit: old asset is deleted
        verify(avatarStorage).delete("hcl-fashion/avatars/old_pub_id");
        // And newly uploaded asset must not be deleted
        verify(avatarStorage, never()).delete("hcl-fashion/avatars/new_pub_id");

        User reloaded = users.findById(testUser.getId()).orElseThrow();
        assertThat(reloaded.getAvatarUrl()).isEqualTo("https://cdn.example.com/new.jpg");
        assertThat(reloaded.getAvatarPublicId()).isEqualTo("hcl-fashion/avatars/new_pub_id");
    }

    @Test
    @DisplayName("Rollback -> asset cũ không bị xóa và asset mới được cleanup")
    void rollbackPreservesOldAssetAndCleansUpNewAsset() {
        testUser.setAvatar("https://cdn.example.com/old.jpg", "hcl-fashion/avatars/old_pub_id");
        users.save(testUser);

        when(avatarStorage.upload(any())).thenReturn(
                new UserAvatarStorageService.StoredAvatar("https://cdn.example.com/new.jpg", "hcl-fashion/avatars/new_pub_id")
        );

        MockMultipartFile file = new MockMultipartFile("file", "new.jpg", "image/jpeg", new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF });

        assertThatThrownBy(() -> {
            transactionTemplate.execute(status -> {
                userService.uploadAvatar(testUser.getId(), file);
                // Trigger rollback
                throw new RuntimeException("Simulated failure before commit");
            });
        }).hasMessageContaining("Simulated failure");

        // Old asset must NOT be deleted
        verify(avatarStorage, never()).delete("hcl-fashion/avatars/old_pub_id");
        // New asset MUST be cleaned up on rollback
        verify(avatarStorage).delete("hcl-fashion/avatars/new_pub_id");

        User reloaded = users.findById(testUser.getId()).orElseThrow();
        assertThat(reloaded.getAvatarUrl()).isEqualTo("https://cdn.example.com/old.jpg");
        assertThat(reloaded.getAvatarPublicId()).isEqualTo("hcl-fashion/avatars/old_pub_id");
    }

    @Test
    @DisplayName("Delete avatar commit thành công -> xóa asset sau commit")
    void deleteAvatarCommitDeletesOldAssetAfterCommit() {
        testUser.setAvatar("https://cdn.example.com/avatar.jpg", "hcl-fashion/avatars/to_delete");
        users.save(testUser);

        transactionTemplate.execute(status -> {
            userService.deleteAvatar(testUser.getId());
            // Inside transaction: old asset must not be deleted yet
            verify(avatarStorage, never()).delete("hcl-fashion/avatars/to_delete");
            return null;
        });

        // After commit: asset is deleted
        verify(avatarStorage).delete("hcl-fashion/avatars/to_delete");

        User reloaded = users.findById(testUser.getId()).orElseThrow();
        assertThat(reloaded.getAvatarUrl()).isNull();
        assertThat(reloaded.getAvatarPublicId()).isNull();
    }

    @Test
    @DisplayName("Delete avatar rollback -> không xóa asset cũ")
    void deleteAvatarRollbackDoesNotDeleteOldAsset() {
        testUser.setAvatar("https://cdn.example.com/avatar.jpg", "hcl-fashion/avatars/keep_me");
        users.save(testUser);

        assertThatThrownBy(() -> {
            transactionTemplate.execute(status -> {
                userService.deleteAvatar(testUser.getId());
                throw new RuntimeException("Simulated error in delete");
            });
        }).hasMessageContaining("Simulated error");

        // Old asset must NOT be deleted
        verify(avatarStorage, never()).delete("hcl-fashion/avatars/keep_me");

        User reloaded = users.findById(testUser.getId()).orElseThrow();
        assertThat(reloaded.getAvatarUrl()).isEqualTo("https://cdn.example.com/avatar.jpg");
        assertThat(reloaded.getAvatarPublicId()).isEqualTo("hcl-fashion/avatars/keep_me");
    }

    @Test
    @DisplayName("Update profile không thay đổi avatar URL và avatar public ID")
    void updateProfileDoesNotChangeAvatar() {
        testUser.setAvatar("https://cdn.example.com/avatar.jpg", "hcl-fashion/avatars/my_avatar");
        users.save(testUser);

        UpdateProfileRequest request = new UpdateProfileRequest("Ten Moi", "0912345678");
        var res = userService.update(testUser.getId(), request);

        assertThat(res.fullName()).isEqualTo("Ten Moi");
        assertThat(res.phone()).isEqualTo("0912345678");
        assertThat(res.avatarUrl()).isEqualTo("https://cdn.example.com/avatar.jpg");

        User reloaded = users.findById(testUser.getId()).orElseThrow();
        assertThat(reloaded.getFullName()).isEqualTo("Ten Moi");
        assertThat(reloaded.getPhone()).isEqualTo("0912345678");
        assertThat(reloaded.getAvatarUrl()).isEqualTo("https://cdn.example.com/avatar.jpg");
        assertThat(reloaded.getAvatarPublicId()).isEqualTo("hcl-fashion/avatars/my_avatar");
    }
}
