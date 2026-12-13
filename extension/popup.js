const form = document.getElementById("form");
const logBtn = document.getElementById("log");
const status = document.getElementById("status");
const tokenInput = document.getElementById("token");

function field(label, id, value = "") {
  return `<label style="display:block;margin-top:6px;">${label}<br>
    <input id="${id}" value="${value.replace(/"/g, "&quot;")}" style="width:100%;"></label>`;
}

// The token is stored in extension storage, so the background script can send it with each request.
tokenInput.addEventListener("change", () => {
  chrome.storage.local.set({ apiToken: tokenInput.value.trim() });
});

async function init() {
  const { apiToken } = await chrome.storage.local.get("apiToken");
  if (apiToken) tokenInput.value = apiToken;
  else document.querySelector("details").open = true;

  const [tab] = await chrome.tabs.query({ active: true, currentWindow: true });
  await chrome.scripting.executeScript({ target: { tabId: tab.id }, files: ["content.js"] });
  const job = await chrome.tabs.sendMessage(tab.id, { type: "EXTRACT_JOB" });

  form.innerHTML =
    field("Company", "company", job.company) +
    field("Position", "title", job.title) +
    field("Date", "date", job.date) +
    field("Location", "location", job.location) +
    field("Link", "url", job.url) +
    `<label style="display:block;margin-top:6px;">Status<br>
      <select id="statusSel" style="width:100%;">
        <option>In progress</option><option>Rejected</option>
      </select></label>` +
    field("Experience expected", "experience", "") +
    `<label style="display:block;margin-top:6px;">Job type<br>
      <select id="jobType" style="width:100%;">
        <option>Hybrid</option><option>Remote</option><option>On-site</option>
      </select></label>`;

  logBtn.disabled = false;
}

logBtn.addEventListener("click", async () => {
  const job = {
    company: document.getElementById("company").value,
    title: document.getElementById("title").value,
    date: document.getElementById("date").value,
    location: document.getElementById("location").value,
    url: document.getElementById("url").value,
    status: document.getElementById("statusSel").value,
    experience: document.getElementById("experience").value,
    jobType: document.getElementById("jobType").value
  };
  status.textContent = "Saving...";
  const res = await chrome.runtime.sendMessage({ type: "LOG_JOB", job });
  status.textContent = res.ok ? "Logged!" : `Error: ${res.error}`;
});

init();
