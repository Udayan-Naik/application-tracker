package com.udayan.job_tracker.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * The React app uses client-side routes such as /app/applications and /app/settings.
 * Those paths aren't files, so a refresh or direct visit must return the app's index.html
 * and let the router handle the page.
 *
 * Paths with a dot (asset files like app.js or index.css) are not matched here, so they
 * still go to the static file handler.
 */
@Controller
public class AppRouteController {

    // The old root page has been retired; the root now opens the React app.
    @GetMapping("/")
    public String root() {
        return "redirect:/app/today";
    }

    @GetMapping({"/app", "/app/", "/app/{page:[^.]*}", "/app/{section:[^.]*}/{page:[^.]*}"})
    public String appRoute() {
        return "forward:/app/index.html";
    }
}
