package com.udayan.job_tracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Page text sent by the extension when auto-fill didn't work. The server cuts it down before use. */
public record ParseRequest(
        @NotBlank String url,
        @NotBlank @Size(max = 200_000) String text
) {
}
