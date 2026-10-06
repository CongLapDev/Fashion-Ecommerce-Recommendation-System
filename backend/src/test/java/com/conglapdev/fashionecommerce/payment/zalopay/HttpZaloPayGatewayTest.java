package com.conglapdev.fashionecommerce.payment.zalopay;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.conglapdev.fashionecommerce.payment.service.PaymentLine;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class HttpZaloPayGatewayTest {
    private MockRestServiceServer server;
    private HttpZaloPayGateway gateway;

    @BeforeEach
    void setUp() {
        var properties = new ZaloPayProperties();
        properties.setEnabled(true);
        properties.setAppId("2553");
        properties.setKey1("create-key");
        properties.setKey2("callback-key");
        properties.setCreateUrl("https://sandbox.example/v2/create");
        properties.setQueryUrl("https://sandbox.example/v2/query");
        properties.setCallbackUrl("https://api.example/payment/callback");
        properties.setRedirectUrl("https://shop.example/payment/result");
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        gateway = new HttpZaloPayGateway(
                properties,
                new ZaloPaySigner(properties.getKey1(), properties.getKey2()),
                builder.build(),
                new ObjectMapper(),
                Clock.fixed(Instant.ofEpochMilli(1_660_717_311_101L), ZoneOffset.UTC));
    }

    @Test
    void createOrderPostsSignedFormAndReturnsPaymentUrl() {
        server.expect(requestTo("https://sandbox.example/v2/create"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(content().string(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("app_id=2553"),
                        org.hamcrest.Matchers.containsString("app_trans_id=220817_order"),
                        org.hamcrest.Matchers.containsString("callback_url=https%3A%2F%2Fapi.example%2Fpayment%2Fcallback"),
                        org.hamcrest.Matchers.containsString("https%3A%2F%2Fclient.example%2Fpayment%2Freturn"),
                        org.hamcrest.Matchers.containsString("%22itemid%22%3A%22SKU-1%22"),
                        org.hamcrest.Matchers.containsString("%22itemquantity%22%3A1"),
                        org.hamcrest.Matchers.containsString("%22itemprice%22%3A10000"),
                        org.hamcrest.Matchers.containsString("mac="))))
                .andRespond(withSuccess(
                        "{\"return_code\":1,\"order_url\":\"https://sandbox.example/pay\"}",
                        MediaType.APPLICATION_JSON));

        var result = gateway.createOrder(new ZaloPayGateway.CreateRequest(
                "220817_order", "customer-1", 10_000,
                List.of(new PaymentLine("SKU-1", "Shirt", 1, 10_000)),
                "https://client.example/payment/return"));

        assertThat(result.paymentUrl()).isEqualTo("https://sandbox.example/pay");
        server.verify();
    }

    @Test
    void createOrderFallsBackToConfiguredRedirectWhenReturnUrlIsBlank() {
        server.expect(requestTo("https://sandbox.example/v2/create"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "https%3A%2F%2Fshop.example%2Fpayment%2Fresult")))
                .andRespond(withSuccess(
                        "{\"return_code\":1,\"order_url\":\"https://sandbox.example/pay\"}",
                        MediaType.APPLICATION_JSON));

        gateway.createOrder(new ZaloPayGateway.CreateRequest(
                "220817_order", "customer-1", 10_000,
                List.of(new PaymentLine("SKU-1", "Shirt", 1, 10_000)), "  "));

        server.verify();
    }

    @Test
    void queryMapsProviderStatuses() {
        server.expect(requestTo("https://sandbox.example/v2/query"))
                .andRespond(withSuccess(
                        "{\"return_code\":1,\"amount\":10000,\"zp_trans_id\":123456}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://sandbox.example/v2/query"))
                .andRespond(withSuccess(
                        "{\"return_code\":2,\"sub_return_code\":-54}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://sandbox.example/v2/query"))
                .andRespond(withSuccess(
                        "{\"return_code\":3,\"is_processing\":true}",
                        MediaType.APPLICATION_JSON));

        var success = gateway.query("220817_order");
        var failed = gateway.query("220817_order");
        var processing = gateway.query("220817_order");

        assertThat(success.status()).isEqualTo(ZaloPayGateway.QueryStatus.SUCCESS);
        assertThat(success.amount()).isEqualTo(10_000);
        assertThat(success.zpTransId()).isEqualTo("123456");
        assertThat(failed.status()).isEqualTo(ZaloPayGateway.QueryStatus.FAILED);
        assertThat(processing.status()).isEqualTo(ZaloPayGateway.QueryStatus.PENDING);
        server.verify();
    }

    @Test
    void propertiesNeverExposeCredentialsThroughToString() {
        var properties = new ZaloPayProperties();
        properties.setAppId("sensitive-app-id");
        properties.setKey1("sensitive-key-one");
        properties.setKey2("sensitive-key-two");

        assertThat(properties.toString())
                .doesNotContain("sensitive-app-id", "sensitive-key-one", "sensitive-key-two");
    }
}
