package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChatUsageRecorderTest {
    @Test void failedRequestRecordsSafeHttpStatusAndReasonWithoutProviderText() throws Exception {
        var events=new ArrayList<Map<String,Object>>();var recorder=new ChatUsageRecorder(json,events::add);
        recorder.request(UUID.randomUUID(),1,"UNDERSTAND",profile,ChatGeneration.unknown(),20,0,"CHAT_PROVIDER_UNAVAILABLE",12000L,503,"PROVIDER_HTTP_503");
        assertThat(events.getFirst()).containsEntry("providerStatus",503).containsEntry("errorReason","PROVIDER_HTTP_503");
        recorder.request(UUID.randomUUID(),2,"UNDERSTAND",profile,ChatGeneration.unknown(),20,0,"CHAT_PROVIDER_AUTH",12000L,999,"private customer data credential-fixture");
        assertThat(events.getLast()).containsEntry("providerStatus",null).containsEntry("errorReason",null);
        assertThat(json.writeValueAsString(events)).doesNotContain("credential-fixture","private customer data");
    }
    private final ObjectMapper json=new ObjectMapper();
    private final ChatProviderProfile profile=new ChatProviderProfile("groq",URI.create("https://api.groq.com/openai/v1"),
            "credential-fixture","openai/gpt-oss-120b",128,Duration.ofSeconds(5),131072,null);

    @Test void missingUsageAndMeasuredZeroRemainDifferent() {
        var events=new ArrayList<Map<String,Object>>();var recorder=new ChatUsageRecorder(json,events::add);var id=UUID.randomUUID();
        recorder.request(id,1,"UNDERSTAND",profile,ChatGeneration.unknown(),1,1,null);
        recorder.request(id,2,"FINISH",profile,new ChatGeneration("groq",profile.model(),profile.model(),
                new ChatGeneration.Usage(0L,0L,null,null,0L),"tool_calls",null),2,1,null);
        assertThat(events.getFirst()).containsEntry("usageAvailable",false).containsEntry("totalTokens",null);
        assertThat(events.getLast()).containsEntry("usageAvailable",true).containsEntry("totalTokens",0L);
        assertThat(events.getLast().get("reasoningTokens")).isNull();
    }

    @Test void providerTotalsAndOutputDoNotCountReasoningTwice() {
        var usage=new ChatGeneration.Usage(10L,20L,7L,4L,30L);
        assertThat(ChatUsageRecorder.actualTotal(usage)).isEqualTo(30L);
        assertThat(ChatUsageRecorder.actualTotal(new ChatGeneration.Usage(10L,20L,7L,null,null))).isEqualTo(30L);
        assertThat(ChatUsageRecorder.actualTotal(new ChatGeneration.Usage(10L,null,null,null,null))).isNull();
        assertThat(ChatUsageRecorder.knownTokens(new ChatGeneration.Usage(10L,null,null,null,null))).isEqualTo(10L);
    }

    @Test void usageEventsContainOnlySafeMetadataAndNeverCredentialsOrProviderText()throws Exception {
        var events=new ArrayList<Map<String,Object>>();var recorder=new ChatUsageRecorder(json,events::add);
        recorder.request(UUID.randomUUID(),1,"FINISH",profile,new ChatGeneration("groq",profile.model(),"customer private text",
                ChatGeneration.Usage.unknown(),"provider error with private text","sk-secret-fixture"),3,0,"CHAT_PROVIDER_AUTH",400L);
        var event=events.getFirst();String serialized=json.writeValueAsString(event);
        assertThat(serialized).doesNotContain("credential-fixture","customer private text","provider error with private text","sk-secret-fixture","Authorization");
        assertThat(event).containsEntry("servedModel",null).containsEntry("providerRequestId",null).containsEntry("reservationEstimate",400L);
        assertThatThrownBy(()->event.put("prompt","not allowed")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test void aBrokenMetricsSinkDoesNotThrowProviderDataIntoTheUserFlow() {
        var recorder=new ChatUsageRecorder(json,event->{throw new IllegalStateException("private sink details");});
        assertThatCode(()->recorder.turn(UUID.randomUUID(),profile,1,10,0,2,1,true,null)).doesNotThrowAnyException();
    }
}
