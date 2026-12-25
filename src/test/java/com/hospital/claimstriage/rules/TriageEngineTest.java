package com.hospital.claimstriage.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TriageEngineTest {

    private static final LocalDateTime ADMITTED = LocalDateTime.of(2026, 6, 10, 10, 0);
    private static final Set<DocumentType> ALL = EnumSet.allOf(DocumentType.class);
    private static final Policy ONE_YEAR_OLD = new Policy(LocalDate.of(2025, 6, 10), 0);

    private final TriageEngine engine = new TriageEngine(ProductRules.hospitalCashV1());

    private ClaimData claim(ClaimType type, Integer formDays, int hours, Integer icuDays, Set<DocumentType> docs) {
        return new ClaimData("C-1", "CUST-1", "City Hospital", type, formDays,
                ADMITTED, ADMITTED.plusHours(hours), icuDays, docs);
    }

    private void check(Decision d, Route route, String amount, String reasonPart) {
        assertEquals(route, d.route());
        assertEquals(new BigDecimal(amount), d.payableAmount());
        assertTrue(d.reasons().toString().contains(reasonPart), d.reasons().toString());
    }

    // ---- The six cases from the brief ----

    @Test
    void case1_cleanClaim() {
        check(engine.decide(claim(ClaimType.ILLNESS, 4, 96, 0, ALL), ONE_YEAR_OLD, List.of()),
                Route.APPROVE, "200", "4 normal");
    }

    @Test
    void case2_icuStay() {
        check(engine.decide(claim(ClaimType.ILLNESS, 5, 120, 2, ALL), ONE_YEAR_OLD, List.of()),
                Route.APPROVE, "350", "2 ICU");
    }

    @Test
    void case3_missingDischargeSummary() {
        Set<DocumentType> docs = EnumSet.complementOf(EnumSet.of(DocumentType.DISCHARGE_SUMMARY));
        ClaimData c = new ClaimData("C-3", "CUST-1", "City Hospital", ClaimType.ILLNESS, 4, null, null, null, docs);
        check(engine.decide(c, ONE_YEAR_OLD, List.of()), Route.REQUEST_DOCUMENTS, "0", "DISCHARGE_SUMMARY");
    }

    @Test
    void case4_waitingPeriod() {
        Policy newPolicy = new Policy(ADMITTED.toLocalDate().minusDays(18), 0);
        check(engine.decide(claim(ClaimType.ILLNESS, 3, 72, 0, ALL), newPolicy, List.of()),
                Route.REFER_TO_ASSESSOR, "0", "18 days");
    }

    @Test
    void case5_inflatedStay() {
        check(engine.decide(claim(ClaimType.ILLNESS, 7, 96, 0, ALL), ONE_YEAR_OLD, List.of()),
                Route.REFER_TO_INVESTIGATION, "0", "7 days, discharge summary shows 4");
    }

    @Test
    void case6_duplicate() {
        PaidClaim paid = new PaidClaim("C-OLD", "CUST-1", "City Hospital",
                ADMITTED.toLocalDate(), ADMITTED.plusHours(96).toLocalDate());
        check(engine.decide(claim(ClaimType.ILLNESS, 4, 96, 0, ALL), ONE_YEAR_OLD, List.of(paid)),
                Route.REFER_TO_INVESTIGATION, "0", "C-OLD");
    }

    // ---- Extra checks for the rules ----

    @Test
    void accidentIsCoveredFromDayOne() {
        Policy startsToday = new Policy(ADMITTED.toLocalDate(), 0);
        check(engine.decide(claim(ClaimType.ACCIDENT, 2, 48, 0, ALL), startsToday, List.of()),
                Route.APPROVE, "100", "2 normal");
    }

    @Test
    void waitingPeriodEndsOnDay30() {
        Policy day29 = new Policy(ADMITTED.toLocalDate().minusDays(29), 0);
        Policy day30 = new Policy(ADMITTED.toLocalDate().minusDays(30), 0);
        ClaimData c = claim(ClaimType.ILLNESS, 2, 48, 0, ALL);
        assertEquals(Route.REFER_TO_ASSESSOR, engine.decide(c, day29, List.of()).route());
        assertEquals(Route.APPROVE, engine.decide(c, day30, List.of()).route());
    }

    @Test
    void stayUnder24HoursGoesToAssessor() {
        check(engine.decide(claim(ClaimType.ILLNESS, 0, 20, 0, ALL), ONE_YEAR_OLD, List.of()),
                Route.REFER_TO_ASSESSOR, "0", "20 hours");
    }

    @Test
    void moreThan30PaidDaysGoesToAssessor() {
        Policy used28 = new Policy(LocalDate.of(2025, 6, 10), 28);
        check(engine.decide(claim(ClaimType.ILLNESS, 4, 96, 0, ALL), used28, List.of()),
                Route.REFER_TO_ASSESSOR, "0", "32 paid days");
    }

    @Test
    void honestDayCountingIsNotSuspicious() {
        // 3 days and 20 hours, customer wrote 4: pay the 3 completed days
        check(engine.decide(claim(ClaimType.ILLNESS, 4, 92, 0, ALL), ONE_YEAR_OLD, List.of()),
                Route.APPROVE, "150", "3 normal");
    }

    @Test
    void shortStayWrittenAsOneDayGoesToAssessor() {
        check(engine.decide(claim(ClaimType.ILLNESS, 1, 20, 0, ALL), ONE_YEAR_OLD, List.of()),
                Route.REFER_TO_ASSESSOR, "0", "20 hours");
    }

    @Test
    void missingValueIsNeverGuessed() {
        check(engine.decide(claim(ClaimType.ILLNESS, 4, 96, null, ALL), ONE_YEAR_OLD, List.of()),
                Route.REFER_TO_ASSESSOR, "0", "ICU days not found");
    }
}
