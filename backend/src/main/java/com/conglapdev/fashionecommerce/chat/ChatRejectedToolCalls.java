package com.conglapdev.fashionecommerce.chat;

import java.util.List;

/** Valid tool envelopes with invalid arguments: orchestration may send bounded correction feedback. */
final class ChatRejectedToolCalls extends IllegalStateException {
    private final List<ChatModel.Call> calls;
    ChatRejectedToolCalls(List<ChatModel.Call> calls,IllegalStateException cause) {
        super("Rejected tool arguments",cause);this.calls=List.copyOf(calls);
    }
    List<ChatModel.Call> calls(){return calls;}
    /** A response envelope was rejected before execution; its arguments must never be reused. */
    boolean finalResponseFormatFailure() {
        if(calls.size()!=1||!calls.getFirst().name().equals("finish_consultation"))return false;
        for(Throwable cause=getCause();cause!=null;cause=cause.getCause())
            if(cause instanceof AiChatTypes.InvalidResponseException) {
                String code=java.util.Objects.toString(cause.getMessage(),"");
                return code.matches("ARGUMENTS_ARRAY_LIMIT_[A-Z_]+_MAX_[0-9]+")
                        ||code.matches("ARGUMENTS_EXPECTED_(OBJECT|STRING|INTEGER|BOOLEAN|ARRAY(?:_[A-Z_]+)?)")
                        ||code.matches("ARGUMENTS_NULL_NOT_ALLOWED(?:_[A-Z_]+)?")||code.startsWith("ARGUMENTS_ARRAY_TOO_SHORT_")||code.startsWith("ARGUMENTS_REQUIRED_PROPERTY_MISSING_")
                        ||java.util.Set.of("ARGUMENTS_REQUIRED_PROPERTY_MISSING","ARGUMENTS_UNKNOWN_PROPERTY",
                                "ARGUMENTS_OBJECT_LIMIT","ARGUMENTS_TEXT_LIMIT","ARGUMENTS_STRUCTURE_LIMIT","ARGUMENTS_ARRAY_TOO_SHORT").contains(code);
            }
        return false;
    }
}
