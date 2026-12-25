package com.hospital.claimstriage.rules;

import java.time.LocalDate;

/** Trusted data from the insurer's system, not from the claim documents. */
public record Policy(LocalDate startDate, int daysAlreadyPaidThisYear) {
}
