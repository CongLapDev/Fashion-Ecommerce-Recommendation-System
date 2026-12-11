package com.conglapdev.fashionecommerce.chat;

/** Provider metadata for one generation. Null counters mean unknown, never zero. */
public record ChatGeneration(String provider, String requestedModel, String servedModel,
                             Usage usage, String finishReason, String requestId) {
    public record Usage(Long inputTokens, Long outputTokens, Long reasoningTokens,
                        Long cachedInputTokens, Long totalTokens) {
        public Usage {
            for (Long value : new Long[]{inputTokens, outputTokens, reasoningTokens, cachedInputTokens, totalTokens})
                if (value != null && value < 0) throw new IllegalArgumentException("Negative token usage");
        }
        public boolean available() { return inputTokens != null || outputTokens != null || totalTokens != null; }
        public static Usage unknown() { return new Usage(null, null, null, null, null); }
    }
    public ChatGeneration { usage = usage == null ? Usage.unknown() : usage; }
    public static ChatGeneration unknown() { return new ChatGeneration(null, null, null, Usage.unknown(), null, null); }
}
