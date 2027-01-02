package com.udayan.job_tracker.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ListingScoringServiceQuotaTest {

    @Test
    void recognisesQuotaErrorsInTheCauseChain() {
        RuntimeException wrapped = new RuntimeException("provider failed",
                new IllegalStateException("429 Too Many Requests"));
        assertThat(ListingScoringService.isQuotaError(wrapped)).isTrue();
        assertThat(ListingScoringService.isQuotaError(
                new RuntimeException("RESOURCE_EXHAUSTED: quota exceeded"))).isTrue();
    }

    @Test
    void otherErrorsAreNotQuotaErrors() {
        assertThat(ListingScoringService.isQuotaError(new RuntimeException("connection reset"))).isFalse();
        assertThat(ListingScoringService.isQuotaError(new RuntimeException())).isFalse();
    }
}
