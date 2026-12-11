package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import com.conglapdev.fashionecommerce.shared.read.ClientIpReader;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ChatControllerTest {
    private final ChatService service = mock(ChatService.class);
    private final RedisChatSessionStore sessions = mock(RedisChatSessionStore.class);
    private final ClientIpReader ips = request -> "127.0.0.1";
    private final ChatController controller = new ChatController(service, sessions, ips);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(controller)
            .setCustomArgumentResolvers(new org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver()).build();
    private final Request request = new Request(UUID.randomUUID(), UUID.randomUUID(), "Tìm áo", null);
    private final UUID secret = UUID.randomUUID();
    private final RedisChatSessionStore.Lease lease = new RedisChatSessionStore.Lease("session", "turn", "lock", Session.empty(), null);
    private final Result result = new Result(request.sessionId(), request.turnId(), "Đã kiểm tra", List.of(), List.of());
    @AfterEach void close() { controller.close(); }
    @ParameterizedTest @ValueSource(booleans={false,true})
    void guestReceivesValidatedResultAndDoneInOneFiniteSseResponse(boolean degraded) throws Exception {
        when(sessions.begin(null, secret, request, "127.0.0.1")).thenReturn(lease);
        when(service.answer(any(), any(), any(), any(), any())).thenReturn(new ChatService.Answer(result, Session.empty(),degraded));
        var opened = mvc.perform(post("/v1/chat/stream").header("X-Chat-Token", secret).contentType(MediaType.APPLICATION_JSON)
                .content(new ObjectMapper().writeValueAsString(request))).andExpect(request().asyncStarted()).andReturn();
        opened.getAsyncResult(5000);
        var body = mvc.perform(asyncDispatch(opened)).andExpect(status().isOk())
                .andExpect(header().string("X-Accel-Buffering", "no")).andReturn().getResponse().getContentAsString();
        assertThat(body).contains("event:result", "event:done").doesNotContain("event:token", "event:error");
        assertThat(body.indexOf("event:result")).isLessThan(body.indexOf("event:done"));
        verify(sessions).finish(eq(lease), eq(request), eq(result), any(Session.class));
        verify(sessions, timeout(1000)).release(lease);
    }
    @Test void providerErrorEmitsControlledErrorWithoutProductResult() throws Exception {
        when(sessions.begin(null, secret, request, "127.0.0.1")).thenReturn(lease);
        when(service.answer(any(), any(), any(), any(), any())).thenThrow(new IllegalStateException("sensitive provider internals"));
        var opened = mvc.perform(post("/v1/chat/stream").header("X-Chat-Token", secret).contentType(MediaType.APPLICATION_JSON)
                .content(new ObjectMapper().writeValueAsString(request))).andReturn();
        opened.getAsyncResult(5000);
        var body = mvc.perform(asyncDispatch(opened)).andReturn().getResponse().getContentAsString();
        assertThat(body).contains("event:error", "CHAT_UNAVAILABLE").doesNotContain("sensitive", "event:result");
        verify(sessions).fail(lease, request);
    }
    @Test void failedCommitEmitsErrorAndNeverPublishesResultOrDone() throws Exception {
        when(sessions.begin(null,secret,request,"127.0.0.1")).thenReturn(lease);
        when(service.answer(any(),any(),any(),any(),any())).thenReturn(new ChatService.Answer(result,Session.empty()));
        doThrow(new IllegalStateException("commit failed")).when(sessions).finish(eq(lease),eq(request),eq(result),any(Session.class));
        var opened=mvc.perform(post("/v1/chat/stream").header("X-Chat-Token",secret).contentType(MediaType.APPLICATION_JSON).content(new ObjectMapper().writeValueAsString(request))).andReturn();
        opened.getAsyncResult(5000);
        var body=mvc.perform(asyncDispatch(opened)).andReturn().getResponse().getContentAsString();
        assertThat(body).contains("event:error").doesNotContain("event:result","event:done","commit failed");verify(sessions).fail(lease,request);
    }
    @Test void invalidUuidAndOversizedMessageAreRejectedBeforeOpeningStream() throws Exception {
        mvc.perform(post("/v1/chat/stream").header("X-Chat-Token", "not-a-uuid").contentType(MediaType.APPLICATION_JSON)
                .content(new ObjectMapper().writeValueAsString(request))).andExpect(status().isBadRequest());
        mvc.perform(post("/v1/chat/stream").header("X-Chat-Token", secret).contentType(MediaType.APPLICATION_JSON)
                .content(new ObjectMapper().writeValueAsString(new Request(request.sessionId(), request.turnId(), "a".repeat(2001), null))))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(sessions, service);
    }
    @Test void preStreamRateLimitReturnsJsonEvenWhenClientAcceptsOnlySse() throws Exception {
        when(sessions.begin(null, secret, request, "127.0.0.1")).thenThrow(
                RedisChatSessionStore.error(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS, "CHAT_RATE_LIMIT"));
        mvc.perform(post("/v1/chat/stream").header("X-Chat-Token", secret).contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_EVENT_STREAM).content(new ObjectMapper().writeValueAsString(request)))
                .andExpect(status().isTooManyRequests()).andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.errorCode").value("CHAT_RATE_LIMIT"));
        verifyNoInteractions(service);
    }
}
