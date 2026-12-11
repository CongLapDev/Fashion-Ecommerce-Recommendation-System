package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import com.google.genai.errors.ApiException;
import java.net.SocketTimeoutException;
import org.junit.jupiter.api.Test;

class ChatFailureTest {
    @Test void quotaAndTimeoutHaveDifferentPublicCodesWithoutProviderMessages() {
        assertThat(ChatFailure.code(new ApiException(429, "RESOURCE_EXHAUSTED", "secret provider data")))
                .isEqualTo("CHAT_PROVIDER_RATE_LIMIT");
        assertThat(ChatFailure.code(new RuntimeException(new SocketTimeoutException("private address"))))
                .isEqualTo("CHAT_TIMEOUT");
        assertThat(ChatFailure.code(new ApiException(503, "UNAVAILABLE", "secret provider data")))
                .isEqualTo("CHAT_PROVIDER_UNAVAILABLE");
        assertThat(ChatFailure.diagnostic(new ApiException(503,"UNAVAILABLE","secret provider data")))
                .isEqualTo("PROVIDER_HTTP_503");
        assertThat(ChatFailure.code(new ApiException(504,"DEADLINE_EXCEEDED","private"))).isEqualTo("CHAT_TIMEOUT");
    }
    @Test void invalidModelDataAndUnexpectedInfrastructureFailuresStaySeparate() {
        assertThat(ChatFailure.diagnostic(AiChatTypes.invalid("MODEL_NO_CONTENT_MAX_TOKENS"))).isEqualTo("MODEL_NO_CONTENT_MAX_TOKENS");
        assertThat(ChatFailure.diagnostic(AiChatTypes.invalid("private data in arbitrary text"))).isEqualTo("INVALID_RESPONSE");
        assertThat(ChatFailure.code(AiChatTypes.invalid("Invalid selected choice"))).isEqualTo("CHAT_INVALID_RESPONSE");
        assertThat(ChatFailure.code(new RuntimeException(AiChatTypes.invalid("Tool budget exceeded")))).isEqualTo("CHAT_INVALID_RESPONSE");
        assertThat(ChatFailure.code(new IllegalStateException("Invalid selected choice"))).isEqualTo("CHAT_UNAVAILABLE");
        assertThat(ChatFailure.code(new IllegalStateException("private connection data"))).isEqualTo("CHAT_UNAVAILABLE");
    }
}
