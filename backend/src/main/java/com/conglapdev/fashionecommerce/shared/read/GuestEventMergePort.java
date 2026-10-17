package com.conglapdev.fashionecommerce.shared.read;

import java.util.UUID;

public interface GuestEventMergePort {
    MergeResult merge(UUID userId, UUID sessionId);

    record MergeResult(int mergedEventCount) {}
}
