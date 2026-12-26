package com.hospital.claimstriage.review;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** What the assessor decided, with the name and reason needed for audit. */
public record HumanReview(Action action, BigDecimal amount, String assessor, String reason, LocalDateTime time) {

    public enum Action { APPROVE, REJECT }
}
