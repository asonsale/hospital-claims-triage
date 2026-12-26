package com.hospital.claimstriage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.hospital.claimstriage.documents.DischargeSummaryReader;
import com.hospital.claimstriage.documents.InsurerRecords;
import com.hospital.claimstriage.documents.PdfText;
import com.hospital.claimstriage.documents.SummaryVerifier;
import com.hospital.claimstriage.rules.Decision;
import com.hospital.claimstriage.rules.Route;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Runs the six sample claims from PDF files to decision.
 * A simple stand-in replaces the AI model, so the tests are fast and do not need Ollama.
 */
class SixClaimPacksTest {

    private static final String FOLDER = "sample-claims";
    private static final Pattern DATE = Pattern.compile("\\d{1,2} [A-Za-z]+ \\d{4}");

    private final ClaimService service =
            new ClaimService(FOLDER, new PdfText(), standInForAi(), new InsurerRecords(FOLDER));

    @Test
    void case1_cleanClaimIsApproved() throws IOException {
        check("case-1-clean", Route.APPROVE, "200");
    }

    @Test
    void case2_icuStayIsApprovedAtTheIcuRate() throws IOException {
        check("case-2-icu", Route.APPROVE, "350");
    }

    @Test
    void case3_missingSummaryIsRequested() throws IOException {
        check("case-3-missing-document", Route.REQUEST_DOCUMENTS, "0");
    }

    @Test
    void case4_waitingPeriodGoesToAssessor() throws IOException {
        check("case-4-waiting-period", Route.REFER_TO_ASSESSOR, "0");
    }

    @Test
    void case5_inflatedStayGoesToInvestigation() throws IOException {
        check("case-5-inflated-stay", Route.REFER_TO_INVESTIGATION, "0");
    }

    @Test
    void case6_duplicateGoesToInvestigation() throws IOException {
        check("case-6-duplicate", Route.REFER_TO_INVESTIGATION, "0");
    }

    private void check(String claim, Route route, String amount) throws IOException {
        Decision decision = service.process(claim).decision();
        assertEquals(route, decision.route());
        assertEquals(new BigDecimal(amount), decision.payableAmount());
    }

    /** The first date in our sample summaries is the admission and the second is the discharge. */
    private static DischargeSummaryReader standInForAi() {
        return text -> {
            Matcher dates = DATE.matcher(text);
            String admission = dates.find() ? dates.group() : null;
            String discharge = dates.find() ? dates.group() : null;
            return SummaryVerifier.verify(text, admission, discharge, null);
        };
    }
}
