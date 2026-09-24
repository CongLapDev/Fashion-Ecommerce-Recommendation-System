package com.conglapdev.fashionecommerce.auth.service;

import com.conglapdev.fashionecommerce.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.time.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class UnverifiedAccountCleanupTest {
    @Test void removesAccountsOlderThanConfiguredRetention() {
        UserRepository users=mock(UserRepository.class);
        UnverifiedAccountCleanup cleanup=new UnverifiedAccountCleanup(users,Duration.ofDays(7));
        Instant before=Instant.now().minus(Duration.ofDays(7)); cleanup.clean(); Instant after=Instant.now().minus(Duration.ofDays(7));
        ArgumentCaptor<Instant> cutoff=ArgumentCaptor.forClass(Instant.class);
        verify(users).deleteByEmailVerifiedAtIsNullAndCreatedAtBefore(cutoff.capture());
        assertThat(cutoff.getValue()).isBetween(before,after);
    }
}
