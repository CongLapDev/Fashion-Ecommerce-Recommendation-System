package com.conglapdev.fashionecommerce.recommendation.consumer;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class RecommendationBindingMigrationTest {
    private final DefaultApplicationArguments arguments = new DefaultApplicationArguments(new String[0]);

    @Test
    void freshBrokerWithoutRecommendationQueueIsQuietNoOp() {
        AmqpAdmin rabbit = mock(AmqpAdmin.class);
        when(rabbit.getQueueProperties(any())).thenReturn(null);

        assertThatCode(() -> new RecommendationBindingMigration(rabbit).run(arguments)).doesNotThrowAnyException();

        verify(rabbit, never()).removeBinding(any(Binding.class));
    }

    @Test
    void cleanupCanRunRepeatedlyWithoutInfoOrWarningNoiseWhenQueueExists(CapturedOutput output) {
        AmqpAdmin rabbit = mock(AmqpAdmin.class);
        when(rabbit.getQueueProperties(any())).thenReturn(new Properties());
        RecommendationBindingMigration migration = new RecommendationBindingMigration(rabbit);

        assertThatCode(() -> {
            migration.run(arguments);
            migration.run(arguments);
        }).doesNotThrowAnyException();

        verify(rabbit, org.mockito.Mockito.times(2)).removeBinding(any(Binding.class));
        assertThat(output.getOut()).doesNotContain("INFO").doesNotContain("WARN");
    }
}
