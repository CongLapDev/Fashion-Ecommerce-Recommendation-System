package com.conglapdev.fashionecommerce.catalog.service;
import com.conglapdev.fashionecommerce.shared.read.TelemetryProductReader;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
@Repository
public class TelemetryProductAdapter implements TelemetryProductReader {
    private final NamedParameterJdbcTemplate jdbc;
    public TelemetryProductAdapter(NamedParameterJdbcTemplate jdbc){this.jdbc=jdbc;}
    public Map<UUID,Product> findNames(Collection<UUID> ids){
        if(ids.isEmpty())return Map.of();
        Map<UUID,Product> result=new HashMap<>();
        jdbc.query("SELECT id,name,slug FROM products WHERE id IN (:ids)",Map.of("ids",ids),rs->{result.put(rs.getObject("id",UUID.class),new Product(rs.getString("name"),rs.getString("slug")));});
        return result;
    }
}
