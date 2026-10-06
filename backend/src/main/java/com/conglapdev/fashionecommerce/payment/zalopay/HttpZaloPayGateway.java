package com.conglapdev.fashionecommerce.payment.zalopay;

import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class HttpZaloPayGateway implements ZaloPayGateway {
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final ZaloPayProperties properties;
    private final ZaloPaySigner signer;
    private final RestClient http;
    private final ObjectMapper json;
    private final Clock clock;

    public HttpZaloPayGateway(
            ZaloPayProperties properties,
            ZaloPaySigner signer,
            @Qualifier("zaloPayRestClient") RestClient http,
            ObjectMapper json,
            Clock clock) {
        this.properties = properties;
        this.signer = signer;
        this.http = http;
        this.json = json;
        this.clock = clock;
    }

    @Override
    public CreateResult createOrder(CreateRequest request) {
        requireConfiguration(properties.isCreateConfigured());
        long appTime = clock.millis();
        String items = write(request.items());
        String embedData = embedData(request);
        String mac = signer.createOrderMac(properties.getAppId(), request.appTransId(), request.appUser(),
                request.amount(), appTime, embedData, items);
        var form = form(
                "app_id", properties.getAppId(),
                "app_user", request.appUser(),
                "app_trans_id", request.appTransId(),
                "app_time", Long.toString(appTime),
                "amount", Long.toString(request.amount()),
                "item", items,
                "embed_data", embedData,
                "description", "HCL Fashion order " + request.appTransId(),
                "callback_url", properties.getCallbackUrl(),
                "mac", mac);
        Map<String, Object> response = post(properties.getCreateUrl(), form);
        if (number(response, "return_code") != 1 || text(response, "order_url").isBlank()) {
            throw providerError("ZALOPAY_CREATE_FAILED", "ZaloPay did not create the payment order");
        }
        return new CreateResult(text(response, "order_url"), response);
    }

    @Override
    public Optional<VerifiedCallback> verifyCallback(String data, String mac) {
        if (!properties.isCallbackConfigured() || !signer.verifyCallback(data, mac)) return Optional.empty();
        try {
            JsonNode body = json.readTree(data);
            if (!properties.getAppId().equals(body.path("app_id").asText())
                    || body.path("app_trans_id").asText().isBlank()
                    || body.path("amount").longValue() <= 0
                    || body.path("zp_trans_id").asText().isBlank()) {
                return Optional.empty();
            }
            return Optional.of(new VerifiedCallback(
                    body.path("app_trans_id").asText(),
                    body.path("amount").longValue(),
                    body.path("zp_trans_id").asText(),
                    json.convertValue(body, MAP_TYPE)));
        } catch (JsonProcessingException | IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    @Override
    public QueryResult query(String appTransId) {
        requireConfiguration(properties.isQueryConfigured());
        var form = form(
                "app_id", properties.getAppId(),
                "app_trans_id", appTransId,
                "mac", signer.queryMac(properties.getAppId(), appTransId));
        Map<String, Object> response = post(properties.getQueryUrl(), form);
        int returnCode = number(response, "return_code");
        QueryStatus status = switch (returnCode) {
            case 1 -> QueryStatus.SUCCESS;
            case 2 -> QueryStatus.FAILED;
            default -> QueryStatus.PENDING;
        };
        return new QueryResult(status, longNumber(response, "amount"), text(response, "zp_trans_id"), response);
    }

    private Map<String, Object> post(String url, LinkedMultiValueMap<String, String> form) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = http.post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(Map.class);
            if (response == null) throw providerError("ZALOPAY_EMPTY_RESPONSE", "ZaloPay returned an empty response");
            return new LinkedHashMap<>(response);
        } catch (RestClientException exception) {
            var error = providerError("ZALOPAY_UNAVAILABLE", "ZaloPay is temporarily unavailable");
            error.initCause(exception);
            throw error;
        }
    }

    private String embedData(CreateRequest request) {
        String returnUrl = request.returnUrl() == null || request.returnUrl().isBlank()
                ? properties.getRedirectUrl()
                : request.returnUrl().trim();
        return write(Map.of("redirecturl", returnUrl));
    }

    private String write(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Payment data cannot be serialized", exception);
        }
    }

    private void requireConfiguration(boolean configured) {
        if (!configured) {
            throw new AppException(HttpStatus.SERVICE_UNAVAILABLE,
                    "ZALOPAY_NOT_CONFIGURED", "ZaloPay is not configured");
        }
    }

    private static LinkedMultiValueMap<String, String> form(String... pairs) {
        var result = new LinkedMultiValueMap<String, String>();
        for (int index = 0; index < pairs.length; index += 2) result.add(pairs[index], pairs[index + 1]);
        return result;
    }

    private static int number(Map<String, Object> source, String key) {
        Object value = source.get(key);
        return value instanceof Number number ? number.intValue() : 0;
    }

    private static long longNumber(Map<String, Object> source, String key) {
        Object value = source.get(key);
        return value instanceof Number number ? number.longValue() : 0;
    }

    private static String text(Map<String, Object> source, String key) {
        Object value = source.get(key);
        return value == null ? "" : value.toString();
    }

    private static AppException providerError(String code, String message) {
        return new AppException(HttpStatus.BAD_GATEWAY, code, message);
    }
}
