const $ = (id) => document.getElementById(id);
const form = $("form");
const logBtn = $("log");
const aiBtn = $("aiFill");
const statusEl = $("status");
const tokenInput = $("token");

const STATUSES = ["Saved", "In progress", "Interviewing", "Rejected", "Offer"];
const JOB_TYPES = ["Hybrid", "Remote", "On-site"];
const TEXT_FIELDS = ["company", "title", "location", "experience"];
// The date is never taken from the AI. It is always today's date from content.js.

// Current choices for the two chip groups.
const choice = { status: "In progress", jobType: "Hybrid" };
// Values the form had when it was built from the page. Used to tell auto-filled values from user edits.
const original = {};
// Set once the user picks a chip themselves, so AI fill doesn't overwrite it.
const chipTouched = { status: false, jobType: false };
const chipRows = {};

function setStatus(text, kind = "") {
  statusEl.textContent = text;
  statusEl.className = `status ${kind}`.trim();
}

// Builds a labelled text input. Values are set with .value, so they are never parsed as HTML.
function field(label, id, value = "") {
  original[id] = value ?? "";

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
  chipRows[key] = row;

  for (const opt of options) {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = "chip";
    btn.textContent = opt;
    btn.setAttribute("aria-pressed", String(choice[key] === opt));
    btn.addEventListener("click", () => {
      chipTouched[key] = true;
      selectChip(key, opt);
    });
    row.append(btn);
  }

  wrap.append(span, row);
  return wrap;
}

function selectChip(key, value) {
  choice[key] = value;
  chipRows[key]?.querySelectorAll(".chip").forEach((c) =>
    c.setAttribute("aria-pressed", String(c.textContent === value))
  );
}

// The token is stored in extension storage, so the background script can send it with each request.
tokenInput.addEventListener("change", () => {
  chrome.storage.local.set({ apiToken: tokenInput.value.trim() });
});

function buildForm(job) {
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
  aiBtn.disabled = false;
}

async function activeTab() {
  const [tab] = await chrome.tabs.query({ active: true, currentWindow: true });
  return tab;
}

async function init() {
  const { apiToken } = await chrome.storage.local.get("apiToken");
  if (apiToken) tokenInput.value = apiToken;
  else $("tokenCard").open = true;

  try {
    const tab = await activeTab();
    await chrome.scripting.executeScript({ target: { tabId: tab.id }, files: ["content.js"] });
    const job = await chrome.tabs.sendMessage(tab.id, { type: "EXTRACT_JOB" });
    buildForm(job);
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

// Fills fields from the AI result. A field is filled only if it is empty or still holds the auto-extracted value.
function applyParsed(fields) {
  let filled = 0;
  let kept = 0;

  for (const key of TEXT_FIELDS) {
    const value = fields[key];
    if (!value) continue;
    const input = $(key);
    if (!input) continue;
    const untouched = input.value.trim() === "" || input.value === original[key];
    if (untouched) {
      input.value = value;
      filled++;
    } else {
      kept++;
    }
  }

  if (fields.jobType && !chipTouched.jobType) {
    selectChip("jobType", fields.jobType);
    filled++;
  }

  return { filled, kept };
}

aiBtn.addEventListener("click", async () => {
  aiBtn.disabled = true;
  logBtn.disabled = true;
  setStatus("Reading page…");

  try {
    const tab = await activeTab();
    await chrome.scripting.executeScript({ target: { tabId: tab.id }, files: ["content.js"] });
    const page = await chrome.tabs.sendMessage(tab.id, { type: "EXTRACT_TEXT" });

    setStatus("Asking the AI…");
    const res = await chrome.runtime.sendMessage({ type: "PARSE_PAGE", page });
    if (!res.ok) {
      setStatus(res.error, "err");
      return;
    }

    const { filled, kept } = applyParsed(res.fields);
    if (filled === 0 && kept === 0) {
      setStatus("The AI didn't find anything new on this page.", "err");
    } else {
      const extra = kept ? ` ${kept} edited field(s) left as they are.` : "";
      setStatus(`Filled ${filled} field(s). Review before logging.${extra}`, "ok");
    }
  } catch (err) {
    setStatus("Couldn't read this page. Open a job posting and try again.", "err");
  } finally {
    aiBtn.disabled = false;
    logBtn.disabled = false;
  }
});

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
