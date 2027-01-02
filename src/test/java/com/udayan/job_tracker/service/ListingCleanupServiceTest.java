package com.udayan.job_tracker.service;

import com.udayan.job_tracker.model.ListingStatus;
import com.udayan.job_tracker.model.RawStatus;
import com.udayan.job_tracker.repository.ListingRepository;
import com.udayan.job_tracker.repository.RawListingRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ListingCleanupServiceTest {

    private final ListingRepository listings = mock(ListingRepository.class);
    private final RawListingRepository rawListings = mock(RawListingRepository.class);
    private final Instant now = Instant.parse("2027-01-10T03:00:00Z");

    @Test
    void deletesUsingACutoffOfNowMinusRetention() {
        Instant cutoff = now.minus(30, ChronoUnit.DAYS);
        when(listings.deleteOlderThan(any(), eq(cutoff))).thenReturn(4);
        when(rawListings.deleteFetchedBefore(any(), eq(cutoff))).thenReturn(7);

        ListingCleanupService.Result result = new ListingCleanupService(listings, rawListings, 30).cleanup(now);

        assertThat(result.listingsDeleted()).isEqualTo(4);
        assertThat(result.rawListingsDeleted()).isEqualTo(7);
    }

    @Test
    void neverDeletesAppliedOrSavedListings() {
        new ListingCleanupService(listings, rawListings, 30).cleanup(now);

        verify(listings).deleteOlderThan(
                java.util.EnumSet.of(ListingStatus.NEW, ListingStatus.SHOWN, ListingStatus.DISMISSED),
                now.minus(30, ChronoUnit.DAYS));
    }

    @Test
    void neverDeletesRawRowsStillWaitingToBeProcessed() {
        new ListingCleanupService(listings, rawListings, 30).cleanup(now);

        verify(rawListings).deleteFetchedBefore(
                java.util.EnumSet.of(RawStatus.PROCESSED, RawStatus.FAILED),
                now.minus(30, ChronoUnit.DAYS));
    }

    @Test
    void rejectsARetentionBelowOneDay() {
        assertThatThrownBy(() -> new ListingCleanupService(listings, rawListings, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
