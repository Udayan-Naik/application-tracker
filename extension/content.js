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

chrome.runtime.onMessage.addListener((msg, sender, sendResponse) => {
  if (msg.type === "EXTRACT_JOB") {
    sendResponse(extractJobDetails());
  }
  return true;
});
