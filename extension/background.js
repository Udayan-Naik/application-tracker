const BACKEND_URL = "http://localhost:8080/applications";

// Forwards a job from the popup to the backend, with the API token.
chrome.runtime.onMessage.addListener((msg, sender, sendResponse) => {
  if (msg.type === "LOG_JOB") {
    (async () => {
      const { apiToken } = await chrome.storage.local.get("apiToken");
      if (!apiToken) {
        sendResponse({ ok: false, error: "No API token set. Open the API token section in the popup." });
        return;
      }
      const res = await fetch(BACKEND_URL, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "Authorization": `Bearer ${apiToken}`
        },
        body: JSON.stringify(msg.job)
      });
      const body = await res.json().catch(() => ({}));
      if (res.status === 401) {
        sendResponse({ ok: false, error: "Token rejected by the backend. Check the API token." });
      } else if (res.ok) {
        sendResponse({ ok: true });
      } else {
        sendResponse({ ok: false, error: body.error || `HTTP ${res.status}` });
      }
    })().catch(err => sendResponse({ ok: false, error: `Backend unreachable: ${err.message}` }));
    return true;
  }

  // Sends the page text to the AI parser. Returns { ok, fields } or { ok: false, error }.
  if (msg.type === "PARSE_PAGE") {
    (async () => {
      const { apiToken } = await chrome.storage.local.get("apiToken");
      if (!apiToken) {
        sendResponse({ ok: false, error: "No API token set. Open the API token section in the popup." });
        return;
      }
      const res = await fetch(`${BACKEND_URL}/parse`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "Authorization": `Bearer ${apiToken}`
        },
        body: JSON.stringify(msg.page)
      });
      if (res.status === 401) {
        sendResponse({ ok: false, error: "Token rejected by the backend. Check the API token." });
      } else if (res.status === 503) {
        // The backend hides error details by default, so the message is set here.
        sendResponse({ ok: false, error: "AI parser unavailable. Is Ollama running?" });
      } else if (res.ok) {
        sendResponse({ ok: true, fields: await res.json() });
      } else {
        sendResponse({ ok: false, error: `Parser failed (HTTP ${res.status})` });
      }
    })().catch(err => sendResponse({ ok: false, error: `Backend unreachable: ${err.message}` }));
    return true;
  }
});
