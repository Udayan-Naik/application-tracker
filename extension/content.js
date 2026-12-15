// The popup injects this file each time it opens or runs AI fill. Chrome keeps the page's script
// scope between injections, so everything lives inside one function. Re-injecting then can't
// redeclare the same names and throw a SyntaxError.
(() => {
  // Today's date as dd/MM/yyyy, the format the backend expects.
  function todayDDMMYYYY() {
    const d = new Date();
    const dd = String(d.getDate()).padStart(2, "0");
    const mm = String(d.getMonth() + 1).padStart(2, "0");
    return `${dd}/${mm}/${d.getFullYear()}`;
  }

  // Pulls job details from JSON-LD JobPosting data first, then falls back to page metadata.
  function extractJobDetails() {
    const details = { title: "", company: "", location: "", url: location.href, date: todayDDMMYYYY() };

    // 1. Try JSON-LD JobPosting schema (works on many career portals)
    for (const script of document.querySelectorAll('script[type="application/ld+json"]')) {
      try {
        const data = JSON.parse(script.textContent);
        const items = Array.isArray(data) ? data : [data];
        for (const item of items) {
          if (item["@type"] === "JobPosting") {
            details.title = item.title || "";
            details.company = item.hiringOrganization?.name || "";
            details.location = item.jobLocation?.address?.addressLocality || "";
            return details;
          }
        }
      } catch (e) { /* ignore malformed JSON-LD */ }
    }

    // 2. Fallback: page metadata and title
    details.title = document.querySelector('meta[property="og:title"]')?.content || document.title;
    details.company = document.querySelector('meta[property="og:site_name"]')?.content || "";
    return details;
  }

  // Visible text of the job posting, for the AI fill button. Scripts, styles and page chrome are removed.
  const PAGE_TEXT_LIMIT = 20000; // the backend cuts it to 8,000 before the model sees it

  function extractPageText() {
    const root = document.querySelector("main, article, [role='main']") || document.body;
    const clone = root.cloneNode(true);
    clone.querySelectorAll("script, style, noscript, svg, iframe, nav, footer, form, button").forEach(el => el.remove());
    const text = clone.textContent.replace(/\s+/g, " ").trim();
    return text.slice(0, PAGE_TEXT_LIMIT);
  }

  // Guard so re-injecting this script on the same page doesn't register the listener twice.
  if (!globalThis.__jobTrackerListening) {
    globalThis.__jobTrackerListening = true;
    chrome.runtime.onMessage.addListener((msg, sender, sendResponse) => {
      if (msg.type === "EXTRACT_JOB") {
        sendResponse(extractJobDetails());
      } else if (msg.type === "EXTRACT_TEXT") {
        sendResponse({ url: location.href, text: extractPageText() });
      }
      return true;
    });
  }
})();
