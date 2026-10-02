package com.conglapdev.fashionecommerce.payment.service;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PaymentLine(
        @JsonProperty("itemid") String sku,
        @JsonProperty("itemname") String name,
        @JsonProperty("itemquantity") int quantity,
        @JsonProperty("itemprice") long unitPrice) {}
