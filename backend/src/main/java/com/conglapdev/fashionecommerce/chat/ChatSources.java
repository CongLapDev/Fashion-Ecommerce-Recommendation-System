package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.invalid;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.regex.Pattern;

/** Server-owned exact quotes; source IDs are valid only for this raw customer message. */
final class ChatSources {
    private static final Pattern ID=Pattern.compile("message:[0-9a-f]{24}:[0-9]{1,4}");
    record Quote(String sourceId,String quotedText,int startUtf16,int endUtf16) {}

    static List<Quote> forMessage(String message) {
        if(message==null||message.isEmpty())return List.of();
        if(message.length()>2000)throw invalid("SOURCE_MESSAGE_TOO_LONG");
        String prefix="message:"+fingerprint(message)+":";
        var quotes=new ArrayList<Quote>();
        for(int start=0;start<message.length();) {
            int end=Math.min(start+500,message.length());
            if(end<message.length()&&Character.isHighSurrogate(message.charAt(end-1))&&Character.isLowSurrogate(message.charAt(end)))end--;
            String quote=message.substring(start,end);
            if(!quote.isBlank())quotes.add(new Quote(prefix+start,quote,start,end));
            start=end;
        }
        return List.copyOf(quotes);
    }
    static boolean validId(String id){return id!=null&&ID.matcher(id).matches();}
    static Quote resolve(String id,String message) {
        if(!validId(id))throw invalid("SOURCE_ID_NOT_IN_CURRENT_MESSAGE");
        return forMessage(message).stream().filter(q->q.sourceId().equals(id)).findFirst()
                .orElseThrow(()->invalid("SOURCE_ID_NOT_IN_CURRENT_MESSAGE"));
    }
    private static String fingerprint(String message) {
        try {
            var digest=MessageDigest.getInstance("SHA-256");
            // Hash the exact UTF-16 units, including any unpaired surrogate, without normalization.
            for(int i=0;i<message.length();i++){char c=message.charAt(i);digest.update((byte)(c>>>8));digest.update((byte)c);}
            return HexFormat.of().formatHex(digest.digest()).substring(0,24);
        } catch(NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }
    private ChatSources() {}
}
