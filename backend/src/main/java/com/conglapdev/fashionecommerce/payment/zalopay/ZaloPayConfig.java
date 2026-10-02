package com.conglapdev.fashionecommerce.payment.zalopay;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(ZaloPayProperties.class)
public class ZaloPayConfig {
    @Bean
    ZaloPaySigner zaloPaySigner(ZaloPayProperties properties) {
        return new ZaloPaySigner(properties.getKey1(), properties.getKey2());
    }

    @Bean
    RestClient zaloPayRestClient(RestClient.Builder builder, ZaloPayProperties properties) {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.getConnectTimeout());
        requestFactory.setReadTimeout(properties.getReadTimeout());
        return builder.requestFactory(requestFactory).build();
    }
}
