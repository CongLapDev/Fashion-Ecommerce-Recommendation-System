package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

class ChatGeminiPhase1SchemaTest {
    @Test void geminiWireOmitsGrammarExpansionButBackendStillEnforcesLimits() {
        var json=new ObjectMapper();
        for(String function:AiSchemas.TOOLS.keySet()) {
            var schema=json.valueToTree(ChatToolDefinitions.parameters(function,Intent.SEARCH,"gemini"));
            assertThat(schema.toString()).doesNotContain("\"anyOf\"","\"maxItems\"","\"minItems\"","\"maxLength\"","\"pattern\"");
        }
        assertThat(json.valueToTree(AiSchemas.schema(Response.class)).at("/properties/suggestedActions/maxItems").asInt()).isEqualTo(4);
        var raw=json.createObjectNode();raw.set("productIds",json.createArrayNode());
        for(int i=0;i<7;i++)raw.withArray("productIds").add(java.util.UUID.randomUUID().toString());
        assertThatThrownBy(()->ChatArgumentsValidator.validate("get_product_details",raw)).hasMessage("ARGUMENTS_ARRAY_LIMIT_DETAILS_PRODUCTIDS_MAX_6");
    }
}
