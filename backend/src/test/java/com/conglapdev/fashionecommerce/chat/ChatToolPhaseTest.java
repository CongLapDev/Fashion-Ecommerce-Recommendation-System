package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static com.conglapdev.fashionecommerce.chat.AiChatTypes.Intent;
import org.junit.jupiter.api.Test;

class ChatToolPhaseTest {
    @org.junit.jupiter.api.Test void optionalReasoningIsReservedForUnderstandingAndComplexTasks() {
        org.assertj.core.api.Assertions.assertThat(ChatToolDefinitions.reasoningForPhase(true,java.util.List.of("understand_turn"),null)).isTrue();
        org.assertj.core.api.Assertions.assertThat(ChatToolDefinitions.reasoningForPhase(true,java.util.List.of("search_products"),AiChatTypes.Intent.OUTFIT)).isFalse();
        org.assertj.core.api.Assertions.assertThat(ChatToolDefinitions.reasoningForPhase(true,java.util.List.of("finish_consultation"),AiChatTypes.Intent.SEARCH)).isFalse();
        org.assertj.core.api.Assertions.assertThat(ChatToolDefinitions.reasoningForPhase(true,java.util.List.of("finish_consultation"),AiChatTypes.Intent.COMPARE)).isTrue();
        org.assertj.core.api.Assertions.assertThat(ChatToolDefinitions.reasoningForPhase(false,java.util.List.of("understand_turn"),null)).isFalse();
    }
    @org.junit.jupiter.api.Test void groqFlatSchemaRetainsRequiredFieldsAndCanonicalGuidance() {
        var schema=new com.fasterxml.jackson.databind.ObjectMapper().valueToTree(ChatToolDefinitions.parameters("understand_turn",null,"groq"));
        var item=schema.path("properties").path("updates").path("items");
        org.assertj.core.api.Assertions.assertThat(item.has("anyOf")).isFalse();
        org.assertj.core.api.Assertions.assertThat(item.path("required").toString()).contains("op","source");
        org.assertj.core.api.Assertions.assertThat(item.path("properties").path("value").path("description").asText()).contains("WORK/HOME/SPORT");
        var source=item.path("properties").path("source");
        assertThat(source.path("properties").has("sourceId")).isTrue();
        assertThat(source.path("properties").has("quotedText")).isFalse();
        assertThat(source.path("required").toString()).isEqualTo("[\"sourceId\"]");
        var nativeSource=new com.fasterxml.jackson.databind.ObjectMapper().valueToTree(AiSchemas.schema(AiChatTypes.Source.class));
        assertThat(nativeSource.path("properties").has("quotedText")).isTrue();
    }
    @org.junit.jupiter.api.Test void finishSchemaOnlyExposesRelevantOptionalPlans() {
        var search=ChatToolDefinitions.parameters("finish_consultation",AiChatTypes.Intent.SEARCH).get("properties").toString();
        org.assertj.core.api.Assertions.assertThat(search).doesNotContain("outfitPlan=","comparisonPoints=").contains("selectedChoices=","narrative=");
        org.assertj.core.api.Assertions.assertThat(ChatToolDefinitions.parameters("finish_consultation",AiChatTypes.Intent.COMPARE).get("properties").toString()).contains("comparisonPoints=");
        org.assertj.core.api.Assertions.assertThat(ChatToolDefinitions.parameters("finish_consultation",AiChatTypes.Intent.OUTFIT).get("properties").toString()).contains("outfitPlan=");
    }
    @Test void storeFactsMustBeReadBeforeAnOverviewCanFinish() {
        assertThat(ChatService.allowedFunctions(Intent.STORE_OVERVIEW,false,0,4)).containsExactly("browse_catalog_overview");
        assertThat(ChatService.allowedFunctions(Intent.STORE_OVERVIEW,true,1,3)).containsExactly("finish_consultation");
    }
    @Test void aGreetingDoesNotExposeUnnecessaryShopReadTools() {
        assertThat(ChatService.allowedFunctions(Intent.GREETING,false,0,4)).containsExactly("finish_consultation");
    }
    @Test void shoppingStillAllowsTheModelToExploreOrAskForClarification() {
        assertThat(ChatService.allowedFunctions(Intent.SEARCH,false,0,4)).containsExactly("browse_catalog_overview","search_products","get_product_details","finish_consultation");
    }
    @Test void terminalBudgetIsReservedAcrossEveryTask() {
        assertThat(ChatService.allowedFunctions(Intent.STORE_OVERVIEW,false,0,1)).containsExactly("finish_consultation");
        assertThat(ChatService.allowedFunctions(Intent.OUTFIT,false,3,3)).containsExactly("finish_consultation");
    }
}
