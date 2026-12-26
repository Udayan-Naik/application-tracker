package com.udayan.job_tracker.controller;

import com.udayan.job_tracker.model.EmploymentType;
import com.udayan.job_tracker.model.Listing;
import com.udayan.job_tracker.model.ListingStatus;
import com.udayan.job_tracker.model.WorkMode;
import com.udayan.job_tracker.service.FeedService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/feed")
public class FeedController {

    private final FeedService feed;

    public FeedController(FeedService feed) {
        this.feed = feed;
    }

    /** Today's listings, newest posting first. */
    @GetMapping("/today")
    public List<TodayListing> today() {
        return feed.forDay(feed.today()).stream().map(TodayListing::from).toList();
    }

    /** Runs fetch, process and selection now, instead of waiting for the scheduled run. */
    @PostMapping("/refresh")
    public FeedService.RunResult refresh() {
        return feed.refresh();
    }

    public record TodayListing(UUID id, String title, String company, String location,
                               WorkMode workMode, EmploymentType jobType, String url,
                               Instant postedAt, ListingStatus status) {

        static TodayListing from(Listing l) {
            return new TodayListing(l.getId(), l.getTitle(), l.getCompany(), l.getLocation(),
                    l.getWorkMode(), l.getJobType(), l.getUrl(), l.getPostedAt(), l.getStatus());
        }
    }
}
