package com.hospital.claimstriage.documents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.hospital.claimstriage.rules.ClaimType;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class DocumentReadingTest {

    private static final String SUMMARY = """
            Patient Meera Shah was admitted to Lakeside Hospital on 06 July 2026 at 09:00 with severe
            pneumonia.
            The patient spent 2 days in the intensive care unit (ICU).
            The patient recovered well and was discharged on 11 July 2026 at 09:00.
            """;

    @Test
    void readsClaimForm() {
        ClaimForm form = ClaimForm.parse("""
                Hospital Cash Claim Form
                Claim ID C-1002
                Customer ID CUST-102
                Policy number POL-102
                Hospital Lakeside Hospital
                Claim type Illness
                Days in hospital claimed 5
                """);
        assertEquals(new ClaimForm("C-1002", "CUST-102", "POL-102", "Lakeside Hospital", ClaimType.ILLNESS, 5), form);
    }

    @Test
    void acceptsValuesWrittenInTheDocument() {
        SummaryValues expected = new SummaryValues(
                LocalDateTime.of(2026, 7, 6, 9, 0), LocalDateTime.of(2026, 7, 11, 9, 0), 2);
        assertEquals(expected, SummaryVerifier.verify(SUMMARY, "06 July 2026 at 09:00", "11 July 2026", "2"));
        assertEquals(expected, SummaryVerifier.verify(SUMMARY, "2026-07-06T09:00", "2026-07-11T09:00", "2 days"));
    }

    @Test
    void refusesInventedValues() {
        assertEquals(SummaryValues.NOTHING_FOUND,
                SummaryVerifier.verify(SUMMARY, "07 July 2026", null, "4"));
    }

    @Test
    void zeroIcuDaysIsAValidValue() {
        String noIcu = SUMMARY.replace("2 days in the", "0 days in the");
        assertEquals(0, SummaryVerifier.verify(noIcu, null, null, null).icuDays());
        assertEquals(0, SummaryVerifier.verify(noIcu, null, null, "0").icuDays());
    }

    @Test
    void icuDaysStayEmptyWhenTheDocumentSaysNothing() {
        assertNull(SummaryVerifier.verify("Patient was treated.", null, null, "0").icuDays());
    }

    @Test
    void refusesTheAdmissionDateAsTheDischargeDate() {
        SummaryValues values = SummaryVerifier.verify(SUMMARY, "2026-07-06T09:00", "2026-07-06T09:00", "2");
        assertEquals(LocalDateTime.of(2026, 7, 6, 9, 0), values.admission());
        assertNull(values.discharge());
    }
}
