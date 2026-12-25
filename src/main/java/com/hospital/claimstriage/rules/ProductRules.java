package com.hospital.claimstriage.rules;

import java.math.BigDecimal;

/** One product's rules as data, so a new product does not need new code. */
public record ProductRules(String version, BigDecimal dailyRate, BigDecimal icuRate,
                           int minimumHours, int maxPaidDaysPerYear, int illnessWaitingDays) {

    public static ProductRules hospitalCashV1() {
        return new ProductRules("HOSPITAL-CASH-V1",
                new BigDecimal("50"), new BigDecimal("100"), 24, 30, 30);
    }
}
