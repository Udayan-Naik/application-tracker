package com.udayan.job_tracker.domain;

import java.util.Arrays;

public enum ApplicationStatus {

    SAVED("Saved"),
    APPLIED("In progress"),
    INTERVIEWING("Interviewing"),
    REJECTED("Rejected"),
    OFFER("Offer");

    private final String sheetLabel;

    ApplicationStatus(String sheetLabel) {
        this.sheetLabel = sheetLabel;
    }

    /** The text shown in the sheet's Status column. */
    public String getSheetLabel() {
        return sheetLabel;
    }

    /** Accepts the sheet labels ("In progress") as well as the enum names ("APPLIED"). */
    public static ApplicationStatus fromInput(String input) {
        String value = input.trim();
        return Arrays.stream(values())
                .filter(s -> s.sheetLabel.equalsIgnoreCase(value) || s.name().equalsIgnoreCase(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown status: " + input));
    }
}
