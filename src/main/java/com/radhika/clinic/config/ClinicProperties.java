package com.radhika.clinic.config;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "clinic")
public record ClinicProperties(String timezone, BigDecimal taxRate) {
}
