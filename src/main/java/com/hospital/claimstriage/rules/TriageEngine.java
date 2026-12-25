package com.hospital.claimstriage.rules;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Decides what happens to a claim. No AI is used here. The first matching step wins. */
public class TriageEngine {

    private final ProductRules rules;

    public TriageEngine(ProductRules rules) {
        this.rules = rules;
    }

    public Decision decide(ClaimData claim, Policy policy, List<PaidClaim> paidClaims) {

        // 1. Missing documents
        List<String> missing = missingDocuments(claim);
        if (!missing.isEmpty()) {
            return result(claim, Route.REQUEST_DOCUMENTS, missing, "Ask the customer for these documents.");
        }

        // 2. Missing or impossible values
        List<String> unclear = unclearValues(claim, policy);
        if (!unclear.isEmpty()) {
            return result(claim, Route.REFER_TO_ASSESSOR, unclear, "Check the original documents.");
        }

        long hours = Duration.between(claim.admission(), claim.discharge()).toHours();
        int stayDays = (int) (hours / 24);   // assumption: only completed 24-hour periods count

        // 3 and 4. Suspicious claims
        List<String> suspicious = suspiciousSigns(claim, paidClaims, stayDays);
        if (!suspicious.isEmpty()) {
            return result(claim, Route.REFER_TO_INVESTIGATION, suspicious, "Hold payment and investigate.");
        }

        // 5. Policy rules
        List<String> failed = failedRules(claim, policy, hours, stayDays);
        if (!failed.isEmpty()) {
            return result(claim, Route.REFER_TO_ASSESSOR, failed,
                    "Cannot approve in full. Assessor to decide on rejection or part payment.");
        }

        // 6. Calculate and approve
        int normalDays = stayDays - claim.icuDays();
        BigDecimal amount = rules.dailyRate().multiply(BigDecimal.valueOf(normalDays))
                .add(rules.icuRate().multiply(BigDecimal.valueOf(claim.icuDays())));
        String reason = "%d normal day(s) x USD %s + %d ICU day(s) x USD %s"
                .formatted(normalDays, rules.dailyRate(), claim.icuDays(), rules.icuRate());
        return new Decision(claim.claimId(), Route.APPROVE, amount, List.of(reason),
                "Approve for payment.", rules.version());
    }

    private List<String> missingDocuments(ClaimData claim) {
        List<String> missing = new ArrayList<>();
        for (DocumentType type : DocumentType.values()) {
            if (!claim.documents().contains(type)) {
                missing.add("Missing document: " + type);
            }
        }
        return missing;
    }

    private List<String> unclearValues(ClaimData claim, Policy policy) {
        List<String> unclear = new ArrayList<>();
        if (claim.customerId() == null) unclear.add("Customer ID not found");
        if (claim.hospital() == null) unclear.add("Hospital name not found");
        if (claim.type() == null) unclear.add("Illness or accident not clear");
        if (claim.daysOnClaimForm() == null) unclear.add("Days on claim form not found");
        if (claim.admission() == null) unclear.add("Admission date not found");
        if (claim.discharge() == null) unclear.add("Discharge date not found");
        if (claim.icuDays() == null) unclear.add("ICU days not found");
        if (!unclear.isEmpty()) {
            return unclear;
        }

        if (!claim.discharge().isAfter(claim.admission())) {
            unclear.add("Discharge is not after admission");
            return unclear;
        }
        long stayDays = Duration.between(claim.admission(), claim.discharge()).toDays();
        if (claim.icuDays() < 0 || claim.icuDays() > stayDays) {
            unclear.add("ICU days do not fit the hospital stay");
        }
        if (claim.daysOnClaimForm() < stayDays) {
            unclear.add("Claim form shows fewer days than the discharge summary");
        }
        if (claim.admission().toLocalDate().isBefore(policy.startDate())) {
            unclear.add("Hospital stay began before the policy started");
        }
        return unclear;
    }

    private List<String> suspiciousSigns(ClaimData claim, List<PaidClaim> paidClaims, int stayDays) {
        List<String> signs = new ArrayList<>();
        for (PaidClaim paid : paidClaims) {
            if (isDuplicate(claim, paid)) {
                signs.add("Same customer, hospital and dates as paid claim " + paid.claimId());
            }
        }
        // Customers may count both the first and last day, so allow that before calling it suspicious.
        long datesInHospital = ChronoUnit.DAYS.between(
                claim.admission().toLocalDate(), claim.discharge().toLocalDate()) + 1;
        if (claim.daysOnClaimForm() > datesInHospital) {
            signs.add("Claim form says %d days, discharge summary shows %d"
                    .formatted(claim.daysOnClaimForm(), stayDays));
        }
        return signs;
    }

    private boolean isDuplicate(ClaimData claim, PaidClaim paid) {
        return claim.customerId().equalsIgnoreCase(paid.customerId())
                && claim.hospital().equalsIgnoreCase(paid.hospital())
                && claim.admission().toLocalDate().equals(paid.admission())
                && claim.discharge().toLocalDate().equals(paid.discharge());
    }

    private List<String> failedRules(ClaimData claim, Policy policy, long hours, int stayDays) {
        List<String> failed = new ArrayList<>();
        if (hours < rules.minimumHours()) {
            failed.add("Stay was %d hours, minimum is %d".formatted(hours, rules.minimumHours()));
        }
        LocalDate admitted = claim.admission().toLocalDate();
        long policyAge = ChronoUnit.DAYS.between(policy.startDate(), admitted);
        if (claim.type() == ClaimType.ILLNESS && policyAge < rules.illnessWaitingDays()) {
            failed.add("Illness stay began %d days after policy start, waiting period is %d days"
                    .formatted(policyAge, rules.illnessWaitingDays()));
        }
        int totalDays = policy.daysAlreadyPaidThisYear() + stayDays;
        if (totalDays > rules.maxPaidDaysPerYear()) {
            failed.add("Total would be %d paid days this year, limit is %d"
                    .formatted(totalDays, rules.maxPaidDaysPerYear()));
        }
        return failed;
    }

    private Decision result(ClaimData claim, Route route, List<String> reasons, String recommendation) {
        return new Decision(claim.claimId(), route, BigDecimal.ZERO, List.copyOf(reasons),
                recommendation, rules.version());
    }
}
