package com.hospital.claimstriage.review;

import com.hospital.claimstriage.review.HumanReview.Action;
import com.hospital.claimstriage.rules.Decision;
import com.hospital.claimstriage.rules.Route;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;

/** The only place where a claim can be rejected, and it always needs a named person and a reason. */
@Service
public class ReviewService {

    private final AuditLog audit;

    public ReviewService(AuditLog audit) {
        this.audit = audit;
    }

    public HumanReview review(Decision decision, Action action, BigDecimal amount, String assessor, String reason) {
        if (decision.route() != Route.REFER_TO_ASSESSOR) {
            throw new IllegalArgumentException("Only claims sent to an assessor can be reviewed here.");
        }
        if (isEmpty(assessor) || isEmpty(reason)) {
            throw new IllegalArgumentException("Assessor name and reason are required.");
        }
        if (action == Action.APPROVE && (amount == null || amount.signum() <= 0)) {
            throw new IllegalArgumentException("Enter the amount to approve.");
        }
        BigDecimal payable = action == Action.APPROVE ? amount : BigDecimal.ZERO;
        HumanReview review = new HumanReview(action, payable, assessor.trim(), reason.trim(), LocalDateTime.now());
        audit.write(decision.claimId(), review.assessor(), action.name(), payable, review.reason(), decision.ruleVersion());
        return review;
    }

    private static boolean isEmpty(String text) {
        return text == null || text.isBlank();
    }
}
