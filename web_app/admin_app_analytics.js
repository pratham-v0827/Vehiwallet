import {
  bindAdminLayout,
  createStatus,
  downloadCsv,
  ensureAdmin,
  fetchCollectionRows,
  formatDateTime,
  inRange,
  parseDateInputToRange,
  setRangePreset,
  toMillis,
  userName
} from "./admin_common.js";
import { escapeHtml } from "./html_utils.js";

bindAdminLayout("app");
const status = createStatus("app-analytics-status");

const userEl = document.getElementById("app-user");
const sourceEl = document.getElementById("app-source");
const fromEl = document.getElementById("app-from");
const toEl = document.getElementById("app-to");
const deviceTableBody = document.querySelector("#device-table tbody");
const issueLog = document.getElementById("issue-log");

const kInstall = document.getElementById("app-install-count");
const kActive = document.getElementById("app-active-users");
const kCrash = document.getElementById("app-crash-count");
const kFeedback = document.getElementById("app-feedback-count");

let users = [];
let filteredUsers = [];
let issueRows = [];

const normalizeIssuesFromUser = (user) => {
  const crashes = Array.isArray(user.app_crash_reports) ? user.app_crash_reports : [];
  const feedbacks = Array.isArray(user.app_feedback_reports) ? user.app_feedback_reports : [];
  const mappedCrashes = crashes.map((row, idx) => ({
    type: "crash",
    uid: user.id,
    user: userName(user),
    email: user.email || "",
    severity: row.severity || "high",
    message: row.message || "",
    page: row.page || "",
    ts_ms: toMillis(row.reportedAt),
    ts_text: formatDateTime(row.reportedAt),
    id: `${user.id}-crash-${idx}`
  }));

  const mappedFeedback = feedbacks.map((row, idx) => ({
    type: row.type || "feedback",
    uid: user.id,
    user: userName(user),
    email: user.email || "",
    severity: "info",
    message: row.message || "",
    page: row.page || "",
    ts_ms: toMillis(row.reportedAt),
    ts_text: formatDateTime(row.reportedAt),
    id: `${user.id}-feedback-${idx}`
  }));

  return [...mappedCrashes, ...mappedFeedback];
};

const applyFilters = () => {
  const selectedUid = userEl.value;
  const selectedSource = sourceEl.value;
  const { from, to } = parseDateInputToRange(fromEl.value, toEl.value);

  filteredUsers = users.filter((u) => {
    const lastActive = toMillis(u.app_last_active_at);
    const source = String(u.app_last_active_source || "").toLowerCase();
    if (selectedUid !== "all" && u.id !== selectedUid) return false;
    if (selectedSource !== "all" && source !== selectedSource) return false;
    if (fromEl.value || toEl.value) {
      if (!lastActive || !inRange(lastActive, from, to)) return false;
    }
    return true;
  });

  const installIds = new Set(filteredUsers.map((u) => u.app_install_id).filter(Boolean));
  const activeUsers = filteredUsers.filter((u) => Boolean(toMillis(u.app_last_active_at))).length;

  issueRows = filteredUsers.flatMap((u) => normalizeIssuesFromUser(u))
    .filter((row) => {
      if (!(fromEl.value || toEl.value)) return true;
      return row.ts_ms ? inRange(row.ts_ms, from, to) : false;
    })
    .sort((a, b) => b.ts_ms - a.ts_ms);

  kInstall.textContent = String(installIds.size);
  kActive.textContent = String(activeUsers);
  kCrash.textContent = String(issueRows.filter((x) => x.type === "crash").length);
  kFeedback.textContent = String(issueRows.filter((x) => x.type !== "crash").length);

  deviceTableBody.innerHTML = "";
  filteredUsers
    .sort((a, b) => toMillis(b.app_last_active_at) - toMillis(a.app_last_active_at))
    .forEach((u) => {
      const tr = document.createElement("tr");
      tr.innerHTML = `
        <td>${escapeHtml(userName(u))}</td>
        <td>${escapeHtml(u.email || "")}</td>
        <td>${escapeHtml(formatDateTime(u.app_last_active_at))}</td>
        <td>${escapeHtml(String(u.app_last_active_source || "unknown").toUpperCase())}</td>
        <td>${escapeHtml(u.app_last_location_label || "Unknown")}</td>
        <td>${escapeHtml(u.app_device_summary || u.app_device_model || u.app_user_agent || "Unknown device")}</td>
      `;
      deviceTableBody.appendChild(tr);
    });

  if (!issueRows.length) {
    issueLog.innerHTML = `<div class="admin-log-item">No crash/feedback reports for selected filters.</div>`;
  } else {
    issueLog.innerHTML = issueRows.map((row) => `
      <div class="admin-log-item">
        <div><strong>${escapeHtml(String(row.type || "").toUpperCase())}</strong> | ${escapeHtml(row.ts_text)}</div>
        <div>${escapeHtml(row.user)} (${escapeHtml(row.email)})</div>
        <div>${escapeHtml(row.message || "No message")}</div>
        <div style="color:#667085;">${escapeHtml(row.page || "")}</div>
      </div>
    `).join("");
  }
};

const load = async () => {
  status.ok("Loading app analytics...");
  users = await fetchCollectionRows("users");

  userEl.innerHTML = `<option value="all">All users</option>${users
    .sort((a, b) => userName(a).localeCompare(userName(b)))
    .map((u) => `<option value="${escapeHtml(u.id)}">${escapeHtml(userName(u))} (${escapeHtml(u.email || "")})</option>`)
    .join("")}`;

  applyFilters();
  status.ok("App analytics loaded.");
};

document.getElementById("app-30d").addEventListener("click", () => {
  setRangePreset(fromEl, toEl, "30d");
  applyFilters();
});

document.getElementById("app-90d").addEventListener("click", () => {
  setRangePreset(fromEl, toEl, "90d");
  applyFilters();
});

document.getElementById("app-all").addEventListener("click", () => {
  setRangePreset(fromEl, toEl, "all");
  applyFilters();
});

document.getElementById("app-apply").addEventListener("click", () => {
  applyFilters();
  status.ok("Filters applied.");
});

[userEl, sourceEl, fromEl, toEl].forEach((el) => {
  el.addEventListener("change", applyFilters);
  el.addEventListener("input", applyFilters);
});

document.getElementById("app-export-summary").addEventListener("click", () => {
  const rows = [{
    installs_proxy: kInstall.textContent,
    active_users: kActive.textContent,
    crash_reports: kCrash.textContent,
    feedback_reports: kFeedback.textContent,
    source_filter: sourceEl.value || "all",
    from_date: fromEl.value || "all",
    to_date: toEl.value || "all"
  }];
  downloadCsv("admin_app_analytics_summary.csv", rows, [
    { key: "installs_proxy", label: "Installs Proxy" },
    { key: "active_users", label: "Active Users" },
    { key: "crash_reports", label: "Crash Reports" },
    { key: "feedback_reports", label: "Feedback Reports" },
    { key: "source_filter", label: "Source Filter" },
    { key: "from_date", label: "From" },
    { key: "to_date", label: "To" }
  ]);
  status.ok("Summary CSV exported.");
});

document.getElementById("app-export-device").addEventListener("click", () => {
  const rows = filteredUsers.map((u) => ({
    user: userName(u),
    email: u.email || "",
    last_active: formatDateTime(u.app_last_active_at),
    last_source: (u.app_last_active_source || "unknown").toUpperCase(),
    location: u.app_last_location_label || "",
    device: u.app_device_summary || u.app_device_model || u.app_user_agent || "",
    install_id: u.app_install_id || ""
  }));

  downloadCsv("admin_app_device_location.csv", rows, [
    { key: "user", label: "User" },
    { key: "email", label: "Email" },
      { key: "last_active", label: "Last Active" },
      { key: "last_source", label: "Last Source" },
      { key: "location", label: "Location" },
      { key: "device", label: "Phone/Device" },
      { key: "install_id", label: "Install ID" }
  ]);
  status.ok("Device/location CSV exported.");
});

document.getElementById("app-export-issues").addEventListener("click", () => {
  const rows = issueRows.map((row) => ({
    type: row.type,
    user: row.user,
    email: row.email,
    severity: row.severity,
    message: row.message,
    page: row.page,
    reported_at: row.ts_text
  }));

  downloadCsv("admin_app_issues.csv", rows, [
    { key: "type", label: "Type" },
    { key: "user", label: "User" },
    { key: "email", label: "Email" },
    { key: "severity", label: "Severity" },
    { key: "message", label: "Message" },
    { key: "page", label: "Page" },
    { key: "reported_at", label: "Reported At" }
  ]);
  status.ok("Issues CSV exported.");
});

ensureAdmin(async () => {
  try {
    await load();
  } catch (err) {
    console.error(err);
    status.error(`Failed to load app analytics: ${err.message || err}`);
  }
});
