package com.hospital.claimstriage.documents;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Accepts an AI answer only when the same value is really written in the document. */
public final class SummaryVerifier {

    private static final Pattern WRITTEN_DATE = Pattern.compile("(\\d{1,2})\\s+([A-Za-z]+)\\s+(\\d{4})");
    private static final Pattern ISO_DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final Pattern WRITTEN_DATE_TIME = Pattern.compile(
            WRITTEN_DATE.pattern() + "\\s+at\\s+(\\d{2}:\\d{2})");
    private static final Pattern ICU_SENTENCE = Pattern.compile(
            "\\b(\\d{1,3})\\s+days?\\s+in\\s+the\\s+intensive\\s+care", Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

    private SummaryVerifier() {
    }

    public static SummaryValues verify(String document, String admission, String discharge, String icuDays) {
        return new SummaryValues(
                findInDocument(document, "admitted", admission),
                findInDocument(document, "discharged", discharge),
                verifyNumber(document, icuDays));
    }

    /**
     * The date must follow the right word, "admitted" or "discharged", with no other number between.
     * The exact date and time are taken from the document, not from the AI.
     */
    private static LocalDateTime findInDocument(String document, String word, String aiValue) {
        LocalDate wanted = parseDate(aiValue);
        if (wanted == null) {
            return null;
        }
        List<LocalDateTime> matches = new ArrayList<>();
        Matcher m = Pattern.compile("(?i)\\b" + word + "\\b\\D{0,100}?" + WRITTEN_DATE_TIME.pattern())
                .matcher(document);
        while (m.find()) {
            LocalDate date = parseDate(m.group());
            if (wanted.equals(date)) {
                matches.add(date.atTime(LocalTime.parse(m.group(4))));
            }
        }
        return matches.size() == 1 ? matches.getFirst() : null;   // two times on one date is unclear
    }

    private static LocalDate parseDate(String text) {
        if (text == null) {
            return null;
        }
        try {
            Matcher iso = ISO_DATE.matcher(text);
            if (iso.find()) {
                return LocalDate.parse(iso.group());
            }
            Matcher written = WRITTEN_DATE.matcher(text);
            if (written.find()) {
                String month = written.group(2).substring(0, 1).toUpperCase(Locale.ENGLISH)
                        + written.group(2).substring(1).toLowerCase(Locale.ENGLISH);
                return LocalDate.parse(written.group(1) + " " + month + " " + written.group(3), FORMAT);
            }
            return null;
        } catch (DateTimeException e) {
            return null;
        }
    }

    /**
     * The number must come from a clear ICU sentence in the document, including "0 days".
     * If the AI gives a different number, the value is unclear and a person checks it.
     */
    private static Integer verifyNumber(String document, String aiValue) {
        Matcher written = ICU_SENTENCE.matcher(document);
        if (!written.find()) {
            return null;
        }
        Integer icuDays = Integer.valueOf(written.group(1));
        if (written.find()) {
            return null;   // two ICU sentences are unclear
        }
        Matcher ai = Pattern.compile("\\d{1,3}").matcher(aiValue == null ? "" : aiValue);
        if (ai.find() && !icuDays.equals(Integer.valueOf(ai.group()))) {
            return null;
        }
        return icuDays;
    }
}
