package com.conglapdev.fashionecommerce.shared.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;

class PageResponseTest {

    @Test
    void fromPageCopiesPaginationMetadata() {
        PageResponse<String> response = PageResponse.from(new PageImpl<>(List.of("item")));

        assertThat(response.content()).containsExactly("item");
        assertThat(response.page()).isZero();
        assertThat(response.totalElements()).isOne();
        assertThat(response.last()).isTrue();
    }
}
