package com.hospital.claimstriage;

import com.hospital.claimstriage.documents.ClaimForm;
import com.hospital.claimstriage.documents.DischargeSummaryReader;
import com.hospital.claimstriage.documents.InsurerRecords;
import com.hospital.claimstriage.documents.PdfText;
import com.hospital.claimstriage.documents.SummaryValues;
import com.hospital.claimstriage.rules.ClaimData;
import com.hospital.claimstriage.rules.Decision;
import com.hospital.claimstriage.rules.DocumentType;
import com.hospital.claimstriage.rules.Policy;
import com.hospital.claimstriage.rules.ProductRules;
import com.hospital.claimstriage.rules.Route;
import com.hospital.claimstriage.rules.TriageEngine;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** One claim from start to finish: find documents, read them, then apply the rules. */
@Service
public class ClaimService {

    private final Path folder;
    private final PdfText pdf;
    private final DischargeSummaryReader summaryReader;
    private final InsurerRecords records;
    private final ProductRules rules = ProductRules.hospitalCashV1();
    private final TriageEngine engine = new TriageEngine(rules);

    public ClaimService(@Value("${claims.folder}") String folder, PdfText pdf,
                        DischargeSummaryReader summaryReader, InsurerRecords records) {
        this.folder = Path.of(folder);
        this.pdf = pdf;
        this.summaryReader = summaryReader;
        this.records = records;
    }

    public List<String> claimNames() throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(Files::isDirectory).map(p -> p.getFileName().toString()).sorted().toList();
        }
    }

    public ClaimResult process(String name) throws IOException {
        if (!claimNames().contains(name)) {
            throw new IllegalArgumentException("Unknown claim");
        }
        long start = System.currentTimeMillis();
        Path claimFolder = folder.resolve(name);
        Set<DocumentType> documents = findDocuments(claimFolder);

        ClaimForm form = documents.contains(DocumentType.CLAIM_FORM)
                ? ClaimForm.parse(pdf.read(claimFolder.resolve("claim-form.pdf")))
                : new ClaimForm(name, null, null, null, null, null);
        SummaryValues summary = documents.contains(DocumentType.DISCHARGE_SUMMARY)
                ? summaryReader.read(pdf.read(claimFolder.resolve("discharge-summary.pdf")))
                : SummaryValues.NOTHING_FOUND;

        ClaimData claim = new ClaimData(form.claimId(), form.customerId(), form.hospital(), form.type(),
                form.daysClaimed(), summary.admission(), summary.discharge(), summary.icuDays(), documents);
        Decision decision = decide(claim, records.findPolicy(form.policyNumber(), form.customerId()));
        return new ClaimResult(claim, decision, (System.currentTimeMillis() - start) / 1000.0);
    }

    private Decision decide(ClaimData claim, Policy policy) throws IOException {
        boolean complete = claim.documents().containsAll(EnumSet.allOf(DocumentType.class));
        if (complete && policy == null) {
            return new Decision(claim.claimId(), Route.REFER_TO_ASSESSOR, BigDecimal.ZERO,
                    List.of("Policy not found for this customer"), "Check the policy number.", rules.version());
        }
        return engine.decide(claim, policy, records.paidClaims());
    }

    /** File names show the document type. In production, documents need to be classified. */
    private Set<DocumentType> findDocuments(Path claimFolder) {
        Set<DocumentType> found = EnumSet.noneOf(DocumentType.class);
        for (DocumentType type : DocumentType.values()) {
            String file = type.name().toLowerCase().replace('_', '-') + ".pdf";
            if (Files.exists(claimFolder.resolve(file))) {
                found.add(type);
            }
        }
        return found;
    }

    public record ClaimResult(ClaimData claim, Decision decision, double seconds) {
    }
}
