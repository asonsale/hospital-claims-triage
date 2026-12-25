package com.hospital.claimstriage.rules;

import java.time.LocalDateTime;
import java.util.Set;

/** Values read from the claim documents. A null means "not found", never a guess. */
public record ClaimData(
        String claimId,
        String customerId,
        String hospital,
        ClaimType type,
        Integer daysOnClaimForm,
        LocalDateTime admission,   // from the discharge summary
        LocalDateTime discharge,   // from the discharge summary
        Integer icuDays,           // 0 when the summary says there was no ICU stay
        Set<DocumentType> documents) {
}
