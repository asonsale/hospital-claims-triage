package com.hospital.claimstriage.documents;

import com.hospital.claimstriage.rules.PaidClaim;
import com.hospital.claimstriage.rules.Policy;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Stands in for the insurer's claims system. In production this would call its REST APIs. */
@Component
public class InsurerRecords {

    private final Path folder;

    public InsurerRecords(@Value("${claims.folder}") String folder) {
        this.folder = Path.of(folder);
    }

    /** Returns null when the policy does not exist or belongs to another customer. */
    public Policy findPolicy(String policyNumber, String customerId) throws IOException {
        for (String[] row : rows("policies.csv")) {
            if (row[0].equals(policyNumber) && row[1].equals(customerId)) {
                return new Policy(LocalDate.parse(row[2]), Integer.parseInt(row[3]));
            }
        }
        return null;
    }

    public List<PaidClaim> paidClaims() throws IOException {
        return rows("paid-claims.csv").stream()
                .map(r -> new PaidClaim(r[0], r[1], r[2], LocalDate.parse(r[3]), LocalDate.parse(r[4])))
                .toList();
    }

    private List<String[]> rows(String file) throws IOException {
        return Files.readAllLines(folder.resolve(file)).stream()
                .skip(1).filter(line -> !line.isBlank()).map(line -> line.split(",")).toList();
    }
}
