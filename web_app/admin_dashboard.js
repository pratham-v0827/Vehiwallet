import {
  bindAdminLayout,
  createStatus,
  downloadCsv,
  ensureAdmin,
  fetchAdminDataset,
  inRange,
  mergeEntries,
  money,
  parseDateInputToRange,
  rowTime,
  setRangePreset,
  toMillis,
  userName
} from "./admin_common.js";

bindAdminLayout("dashboard");
const status = createStatus("dashboard-status");

const fromEl = document.getElementById("range-from");
const toEl = document.getElementById("range-to");

const kTotalUsers = document.getElementById("k-total-users");
const kActiveUsers = document.getElementById("k-active-users");
const kTotalEntries = document.getElementById("k-total-entries");
const kTotalSpend = document.getElementById("k-total-spend");
const kSystemHealth = document.getElementById("k-system-health");

const kFuelEntries = document.getElementById("k-fuel-entries");
const kServiceEntries = document.getElementById("k-service-entries");
const kOtherEntries = document.getElementById("k-other-entries");
const kLastActivity = document.getElementById("k-last-activity");

let dataset = { users: [], fuelLogs: [], serviceLogs: [], otherCharges: [] };

const applyView = () => {
  const { from, to } = parseDateInputToRange(fromEl.value, toEl.value);
  const usersByUid = new Map(dataset.users.map((u) => [u.id, u]));
  const merged = mergeEntries(dataset, usersByUid);
  const rangedEntries = merged.filter((entry) => inRange(entry.date_ms, from, to));

  const activeUserSet = new Set(
    rangedEntries
      .map((entry) => entry.uid)
      .filter(Boolean)
      .filter((uid) => (usersByUid.get(uid)?.status || "active") === "active")
  );

  const fuelCount = rangedEntries.filter((x) => x.category === "fuel").length;
  const serviceCount = rangedEntries.filter((x) => x.category === "service").length;
  const otherCount = rangedEntries.filter((x) => x.category === "other").length;
  const totalSpend = rangedEntries.reduce((s, x) => s + Number(x.amount || 0), 0);

  const lastActivityRow = rangedEntries[0] || merged[0];
  const freshnessHours = lastActivityRow ? (Date.now() - lastActivityRow.date_ms) / (1000 * 60 * 60) : 999;
  const unhealthy = freshnessHours > 72;

  kTotalUsers.textContent = String(dataset.users.length);
  kActiveUsers.textContent = String(activeUserSet.size);
  kTotalEntries.textContent = String(rangedEntries.length);
  kTotalSpend.textContent = money(totalSpend);

  kFuelEntries.textContent = String(fuelCount);
  kServiceEntries.textContent = String(serviceCount);
  kOtherEntries.textContent = String(otherCount);
  kLastActivity.textContent = lastActivityRow ? new Date(lastActivityRow.date_ms).toLocaleString() : "�";
  kSystemHealth.textContent = unhealthy ? "Warning" : "Healthy";

  return {
    from: fromEl.value || "all",
    to: toEl.value || "all",
    totalUsers: dataset.users.length,
    activeUsers: activeUserSet.size,
    totalEntries: rangedEntries.length,
    totalSpend,
    fuelEntries: fuelCount,
    serviceEntries: serviceCount,
    otherEntries: otherCount,
    lastActivity: lastActivityRow ? new Date(lastActivityRow.date_ms).toISOString() : "none",
    systemHealth: unhealthy ? "warning" : "healthy"
  };
};

const load = async () => {
  status.ok("Loading dashboard data...");
  dataset = await fetchAdminDataset();

  dataset.users = dataset.users.map((u) => ({
    ...u,
    display_name: userName(u),
    createdAtMs: toMillis(u.createdAt)
  }));

  applyView();
  status.ok("Dashboard updated.");
};

document.getElementById("preset-7d").addEventListener("click", () => {
  setRangePreset(fromEl, toEl, "7d");
  applyView();
});

document.getElementById("preset-30d").addEventListener("click", () => {
  setRangePreset(fromEl, toEl, "30d");
  applyView();
});

document.getElementById("preset-90d").addEventListener("click", () => {
  setRangePreset(fromEl, toEl, "90d");
  applyView();
});

document.getElementById("preset-all").addEventListener("click", () => {
  setRangePreset(fromEl, toEl, "all");
  applyView();
});

document.getElementById("apply-range").addEventListener("click", () => {
  applyView();
  status.ok("Range filter applied.");
});

document.getElementById("export-dashboard").addEventListener("click", () => {
  const snapshot = applyView();
  downloadCsv(
    "admin_dashboard_summary.csv",
    [
      { metric: "from", value: snapshot.from },
      { metric: "to", value: snapshot.to },
      { metric: "total_users", value: snapshot.totalUsers },
      { metric: "active_users", value: snapshot.activeUsers },
      { metric: "total_entries", value: snapshot.totalEntries },
      { metric: "total_spend", value: snapshot.totalSpend },
      { metric: "fuel_entries", value: snapshot.fuelEntries },
      { metric: "service_entries", value: snapshot.serviceEntries },
      { metric: "other_entries", value: snapshot.otherEntries },
      { metric: "last_activity", value: snapshot.lastActivity },
      { metric: "system_health", value: snapshot.systemHealth }
    ],
    [
      { key: "metric", label: "Metric" },
      { key: "value", label: "Value" }
    ]
  );
  status.ok("Dashboard CSV exported.");
});

ensureAdmin(async () => {
  try {
    await load();
  } catch (err) {
    console.error(err);
    status.error(`Failed to load dashboard: ${err.message || err}`);
  }
});
