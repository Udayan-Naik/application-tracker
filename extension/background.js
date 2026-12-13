const BACKEND_URL = "http://localhost:8080/applications";

// Forwards a job from the popup to the backend, which saves it and appends it to the sheet.
chrome.runtime.onMessage.addListener((msg, sender, sendResponse) => {
  if (msg.type === "LOG_JOB") {
    fetch(BACKEND_URL, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(msg.job)
    })
      .then(async res => {
        const body = await res.json().catch(() => ({}));
        if (res.ok) sendResponse({ ok: true });
        else sendResponse({ ok: false, error: body.error || `HTTP ${res.status}` });
      })
      .catch(err => sendResponse({ ok: false, error: `Backend unreachable: ${err.message}` }));
    return true;
  }
});
