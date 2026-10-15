package com.conglapdev.fashionecommerce.support.demo;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader;
import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class DemoReplayBehaviorReaderTest {
    @Test void excludesRealOtherRunsBoundaryAndFutureWithoutMutatingSource() {
        var jdbc=mock(JdbcTemplate.class);
        when(jdbc.queryForObject("SELECT current_database()",String.class)).thenReturn("fashion_ecommerce_demo_db");
        var source=mock(UserBehaviorReader.class);
        var b=Instant.parse("2026-10-14T06:00:00Z");
        var events=List.of(event(Map.of("synthetic",true,"seedRunId","cohort"),b.minusSeconds(1)),
                event(Map.of("synthetic",true,"seedRunId","other"),b.minusSeconds(1)),
                event(Map.of(),b.minusSeconds(1)),event(Map.of("synthetic",true,"seedRunId","cohort"),b),
                event(Map.of("synthetic",true,"seedRunId","cohort"),b.plusSeconds(1)));
        when(source.findAllUpTo(b)).thenReturn(events);
        var reader=new DemoReplayBehaviorReader(source,"cohort",jdbc,14);
        assertThat(reader.findAllUpTo(b)).containsExactly(events.getFirst());
        assertThat(events).hasSize(5);
        verify(source).findAllUpTo(b);
    }
    private UserBehaviorReader.BehaviorEvent event(Map<String,Object> metadata,Instant at) {
        return new UserBehaviorReader.BehaviorEvent(UUID.randomUUID(),UUID.randomUUID(),null,UserEventType.VIEW_PRODUCT,UUID.randomUUID(),UUID.randomUUID(),metadata,at);
    }
}
