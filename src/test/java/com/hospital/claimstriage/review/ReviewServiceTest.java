package com.hospital.claimstriage.review;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hospital.claimstriage.review.HumanReview.Action;
import com.hospital.claimstriage.rules.Decision;
import com.hospital.claimstriage.rules.Route;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReviewServiceTest {

    private final Path file = newFile();
    private final ReviewService service = new ReviewService(new AuditLog(file.toString()));

    @Test
    void assessorCanRejectWithAReason() throws IOException {
        HumanReview review = service.review(decision(Route.REFER_TO_ASSESSOR), Action.REJECT, null, "Asha", "Waiting period");
        assertEquals(Action.REJECT, review.action());
        assertTrue(Files.readString(file).contains("C-1004 | Asha | REJECT | USD 0 | Waiting period"), "audit line");
    }

    @Test
    void nobodyCanRejectWithoutNameAndReason() {
        Decision d = decision(Route.REFER_TO_ASSESSOR);
        assertThrows(IllegalArgumentException.class, () -> service.review(d, Action.REJECT, null, " ", "Reason"));
        assertThrows(IllegalArgumentException.class, () -> service.review(d, Action.REJECT, null, "Asha", ""));
    }

    @Test
    void approvalNeedsAnAmount() {
        Decision d = decision(Route.REFER_TO_ASSESSOR);
        assertThrows(IllegalArgumentException.class, () -> service.review(d, Action.APPROVE, null, "Asha", "Exception"));
        assertEquals(new BigDecimal("150"),
                service.review(d, Action.APPROVE, new BigDecimal("150"), "Asha", "Exception").amount());
    }

    @Test
    void otherRoutesCannotBeRejectedHere() {
        assertThrows(IllegalArgumentException.class,
                () -> service.review(decision(Route.APPROVE), Action.REJECT, null, "Asha", "Reason"));
    }

    @Test
    void oneReviewIsAlwaysOneAuditLine() throws IOException {
        service.review(decision(Route.REFER_TO_ASSESSOR), Action.REJECT, null, "Asha", "First\nfalse | record");
        assertEquals(1, Files.readAllLines(file).size());
    }

    private static Decision decision(Route route) {
        return new Decision("C-1004", route, BigDecimal.ZERO, List.of("reason"), "Check", "V1");
    }

    private static Path newFile() {
        try {
            Path path = Files.createTempFile("audit", ".txt");
            path.toFile().deleteOnExit();
            return path;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
