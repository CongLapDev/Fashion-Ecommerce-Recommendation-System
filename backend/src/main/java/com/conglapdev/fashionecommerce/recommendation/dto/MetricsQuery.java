package com.conglapdev.fashionecommerce.recommendation.dto;
import java.time.*;
public record MetricsQuery(String range,LocalDate from,LocalDate to,Instant asOf,String placement,String poolSource,Integer minImpressions) {}
