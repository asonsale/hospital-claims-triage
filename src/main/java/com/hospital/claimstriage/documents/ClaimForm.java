package com.hospital.claimstriage.documents;

import com.hospital.claimstriage.rules.ClaimType;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The claim form has fixed labels, so plain Java reads it. No AI is needed. */
public record ClaimForm(String claimId, String customerId, String policyNumber,
                        String hospital, ClaimType type, Integer daysClaimed) {

    public static ClaimForm parse(String text) {
        String days = value(text, "Days in hospital claimed");
        String type = value(text, "Claim type");
        return new ClaimForm(
                value(text, "Claim ID"),
                value(text, "Customer ID"),
                value(text, "Policy number"),
                value(text, "Hospital"),
                "Illness".equalsIgnoreCase(type) ? ClaimType.ILLNESS
                        : "Accident".equalsIgnoreCase(type) ? ClaimType.ACCIDENT : null,
                days != null && days.matches("\\d{1,3}") ? Integer.valueOf(days) : null);
    }

    private static String value(String text, String label) {
        Matcher m = Pattern.compile("(?m)^\\s*" + Pattern.quote(label) + "[ \\t]+(?!Cash)(\\S.*?)\\s*$").matcher(text);
        return m.find() ? m.group(1) : null;
    }
}
