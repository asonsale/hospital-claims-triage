package com.hospital.claimstriage.rules;

import java.math.BigDecimal;
import java.util.List;

/** Everything the audit needs: result, amount, reasons, recommendation and rule version. */
public record Decision(String claimId, Route route, BigDecimal payableAmount,
                       List<String> reasons, String recommendation, String ruleVersion) {
}
