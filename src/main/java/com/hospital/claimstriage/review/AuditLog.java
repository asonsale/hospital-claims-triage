package com.hospital.claimstriage.review;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Adds one line for each decision and never changes old lines. Production needs a protected database table. */
@Component
public class AuditLog {

    private final Path file;

    public AuditLog(@Value("${audit.file:audit-log.txt}") String file) {
        this.file = Path.of(file);
    }

    public synchronized void write(String claimId, String decidedBy, String result, BigDecimal amount,
                                   String reason, String ruleVersion) {
        String line = String.join(" | ", LocalDateTime.now().withNano(0).toString(), clean(claimId), clean(decidedBy),
                result, "USD " + amount, clean(reason), ruleVersion);
        try {
            Files.writeString(file, line + System.lineSeparator(), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot save the audit record", e);
        }
    }

    /** Keeps one record on one line, so nobody can add a false record through a text box. */
    private static String clean(String text) {
        return text == null ? "-" : text.replaceAll("[\\r\\n|]+", " ");
    }
}
