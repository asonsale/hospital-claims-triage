package com.hospital.claimstriage.rules;

/** There is no REJECT route: only a human assessor can reject a claim. */
public enum Route { APPROVE, REQUEST_DOCUMENTS, REFER_TO_ASSESSOR, REFER_TO_INVESTIGATION }
