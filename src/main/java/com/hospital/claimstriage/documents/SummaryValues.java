package com.hospital.claimstriage.documents;

import java.time.LocalDateTime;

/** Values from the discharge summary. A null means "not found or not verified". */
public record SummaryValues(LocalDateTime admission, LocalDateTime discharge, Integer icuDays) {

    public static final SummaryValues NOTHING_FOUND = new SummaryValues(null, null, null);
}
