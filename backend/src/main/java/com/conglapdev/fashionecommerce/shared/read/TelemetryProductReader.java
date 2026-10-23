package com.conglapdev.fashionecommerce.shared.read;
import java.util.*;
public interface TelemetryProductReader {
    record Product(String name,String slug) {}
    Map<UUID,Product> findNames(Collection<UUID> ids);
}
