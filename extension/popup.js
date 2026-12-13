const $ = (id) => document.getElementById(id);
const form = $("form");
const logBtn = $("log");
const statusEl = $("status");
const tokenInput = $("token");

const STATUSES = ["Saved", "In progress", "Interviewing", "Rejected", "Offer"];
const JOB_TYPES = ["Hybrid", "Remote", "On-site"];

// Current choices for the two chip groups.
const choice = { status: "In progress", jobType: "Hybrid" };

function setStatus(text, kind = "") {
  statusEl.textContent = text;
  statusEl.className = `status ${kind}`.trim();
}

// Builds a labelled text input. Values are set with .value, so they are never parsed as HTML.
function field(label, id, value = "") {
  const wrap = document.createElement("label");
  wrap.className = "field";

  const span = document.createElement("span");
  span.textContent = label;

  const input = document.createElement("input");
  input.type = "text";
  input.id = id;
  input.value = value ?? "";

  wrap.append(span, input);
  return wrap;
}

// Builds a row of toggle chips. Exactly one chip is pressed at a time.
function chipGroup(label, key, options) {
  const wrap = document.createElement("div");
  wrap.className = "field";

  const span = document.createElement("span");
  span.textContent = label;

  const row = document.createElement("div");
  row.className = "chips";
  row.setAttribute("role", "group");
  row.setAttribute("aria-label", label);

  for (const opt of options) {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = "chip";
    btn.textContent = opt;
    btn.setAttribute("aria-pressed", String(choice[key] === opt));
    btn.addEventListener("click", () => {
      choice[key] = opt;
      row.querySelectorAll(".chip").forEach((c) =>
        c.setAttribute("aria-pressed", String(c.textContent === opt))
      );
    });
    row.append(btn);
  }

  wrap.append(span, row);
  return wrap;
}

// The token is stored in extension storage, so the background script can send it with each request.
tokenInput.addEventListener("change", () => {
  chrome.storage.local.set({ apiToken: tokenInput.value.trim() });
});

async function init() {
  const { apiToken } = await chrome.storage.local.get("apiToken");
  if (apiToken) tokenInput.value = apiToken;
  else $("tokenCard").open = true;

  try {
    const [tab] = await chrome.tabs.query({ active: true, currentWindow: true });
    await chrome.scripting.executeScript({ target: { tabId: tab.id }, files: ["content.js"] });
    const job = await chrome.tabs.sendMessage(tab.id, { type: "EXTRACT_JOB" });

    form.replaceChildren(
      field("Company", "company", job.company),
      field("Position", "title", job.title),
      field("Date", "date", job.date),
      field("Location", "location", job.location),
      field("Link", "url", job.url),
      chipGroup("Status", "status", STATUSES),
      field("Experience expected", "experience"),
      chipGroup("Job type", "jobType", JOB_TYPES)
    );
    logBtn.disabled = false;
    setStatus("");
  } catch (err) {
    // Happens on pages where scripts can't run (for example chrome:// pages) or when the content script fails.
    form.replaceChildren();
    const msg = document.createElement("p");
    msg.className = "muted";
    msg.textContent = "Can't read this page. Open a job posting and try again.";
    form.append(msg);
    setStatus("");
  }
}

logBtn.addEventListener("click", async () => {
  const job = {
    company: $("company").value,
    title: $("title").value,
    date: $("date").value,
    location: $("location").value,
    url: $("url").value,
    status: choice.status,
    experience: $("experience").value,
    jobType: choice.jobType
  };

  logBtn.disabled = true;
  setStatus("Saving…");
  const res = await chrome.runtime.sendMessage({ type: "LOG_JOB", job });
  if (res.ok) {
    setStatus("Logged!", "ok");
  } else {
    setStatus(`Error: ${res.error}`, "err");
    logBtn.disabled = false;
  }
});

init();
