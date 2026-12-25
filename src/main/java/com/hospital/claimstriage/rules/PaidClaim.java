package com.hospital.claimstriage.rules;

import java.time.LocalDate;

public record PaidClaim(String claimId, String customerId, String hospital,
                        LocalDate admission, LocalDate discharge) {
}
