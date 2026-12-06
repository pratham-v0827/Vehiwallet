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
  setRangePreset,
  userName
} from "./admin_common.js";
import { escapeHtml } from "./html_utils.js";

bindAdminLayout("analytics");
const status = createStatus("analytics-status");

const userEl = document.getElementById("analytics-user");
const categoryEl = document.getElementById("analytics-category");
const fromEl = document.getElementById("analytics-from");
const toEl = document.getElementById("analytics-to");

const kTotalEntries = document.getElementById("ua-total-entries");
const kTotalSpend = document.getElementById("ua-total-spend");
const kAvgMileage = document.getElementById("ua-avg-mileage");
const kCostKm = document.getElementById("ua-cost-km");

let dataset = { users: [], fuelLogs: [], serviceLogs: [], otherCharges: [] };
let mergedEntries = [];
let filteredEntries = [];
let chartEntries;
let chartSpend;
let chartMileage;

const bucketsByDate = (rows, valueFn) => {
  const map = new Map();
  rows.forEach((row) => {
    const d = new Date(row.date_ms);
    const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
    map.set(key, (map.get(key) || 0) + valueFn(row));
  });
  return [...map.entries()].sort((a, b) => a[0].localeCompare(b[0]));
};

const buildChart = (node, prev, type, labels, datasetObj) => {
  if (prev) prev.destroy();
  return new Chart(node, {
    type,
    data: {
      labels,
      datasets: [datasetObj]
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      plugins: {
        legend: { display: true }
      },
      scales: {
        y: { beginAtZero: true }
      }
    }
  });
};

const applyFilters = () => {
  const { from, to } = parseDateInputToRange(fromEl.value, toEl.value);
  const selectedUser = userEl.value;
  const category = categoryEl.value;

  filteredEntries = mergedEntries.filter((entry) => {
    if (selectedUser !== "all" && entry.uid !== selectedUser) return false;
    if (category !== "all" && entry.category !== category) return false;
    return inRange(entry.date_ms, from, to);
  });

  const totalSpend = filteredEntries.reduce((s, x) => s + Number(x.amount || 0), 0);
  const fuelOnly = filteredEntries.filter((x) => x.category === "fuel");
  const avgMileageValues = fuelOnly.map((x) => x.mileage).filter((x) => Number.isFinite(Number(x)));
  const avgMileage = avgMileageValues.length
    ? avgMileageValues.reduce((s, x) => s + Number(x), 0) / avgMileageValues.length
    : null;

  let costPerKm = null;
  const sortedFuel = [...fuelOnly].sort((a, b) => a.date_ms - b.date_ms);
  if (sortedFuel.length >= 2) {
    const first = sortedFuel.find((x) => Number(x.odometer) > 0);
    const last = [...sortedFuel].reverse().find((x) => Number(x.odometer) > 0);
    const distance = Number(last?.odometer || 0) - Number(first?.odometer || 0);
    if (distance > 0) costPerKm = totalSpend / distance;
  }

  kTotalEntries.textContent = String(filteredEntries.length);
  kTotalSpend.textContent = money(totalSpend);
  kAvgMileage.textContent = avgMileage ? `${avgMileage.toFixed(2)} km/L` : "NA";
  kCostKm.textContent = costPerKm ? `${costPerKm.toFixed(2)} INR/km` : "NA";

  const entryBuckets = bucketsByDate(filteredEntries, () => 1);
  const spendBuckets = bucketsByDate(filteredEntries, (row) => Number(row.amount || 0));
  const mileageBuckets = bucketsByDate(fuelOnly.filter((x) => x.mileage), (row) => Number(row.mileage || 0));

  const entryLabels = entryBuckets.map(([k]) => k);
  const spendLabels = spendBuckets.map(([k]) => k);
  const mileageLabels = mileageBuckets.map(([k]) => k);

  chartEntries = buildChart(
    document.getElementById("chart-entries"),
    chartEntries,
    "line",
    entryLabels,
    {
      label: "Entries",
      data: entryBuckets.map(([, v]) => v),
      borderColor: "#0e7c7b",
      backgroundColor: "rgba(14, 124, 123, 0.16)",
      fill: true,
      tension: 0.25
    }
  );

  chartSpend = buildChart(
    document.getElementById("chart-spend"),
    chartSpend,
    "bar",
    spendLabels,
    {
      label: "Spend",
      data: spendBuckets.map(([, v]) => Number(v.toFixed(2))),
      backgroundColor: "rgba(29, 78, 216, 0.72)"
    }
  );

  chartMileage = buildChart(
    document.getElementById("chart-mileage"),
    chartMileage,
    "line",
    mileageLabels,
    {
      label: "Mileage",
      data: mileageBuckets.map(([, v]) => Number(v.toFixed(2))),
      borderColor: "#f97316",
      backgroundColor: "rgba(249, 115, 22, 0.16)",
      fill: true,
      tension: 0.25
    }
  );
};

const load = async () => {
  status.ok("Loading analytics dataset...");
  dataset = await fetchAdminDataset();
  const usersByUid = new Map(dataset.users.map((u) => [u.id, u]));

  mergedEntries = mergeEntries(dataset, usersByUid);

  userEl.innerHTML = `<option value="all">All users</option>${dataset.users
    .sort((a, b) => userName(a).localeCompare(userName(b)))
    .map((u) => `<option value="${escapeHtml(u.id)}">${escapeHtml(userName(u))} (${escapeHtml(u.email || "")})</option>`)
    .join("")}`;

  applyFilters();
  status.ok("User analytics loaded.");
};

document.getElementById("analytics-30d").addEventListener("click", () => {
  setRangePreset(fromEl, toEl, "30d");
  applyFilters();
});

document.getElementById("analytics-90d").addEventListener("click", () => {
  setRangePreset(fromEl, toEl, "90d");
  applyFilters();
});

document.getElementById("analytics-all").addEventListener("click", () => {
  setRangePreset(fromEl, toEl, "all");
  applyFilters();
});

document.getElementById("analytics-apply").addEventListener("click", () => {
  applyFilters();
  status.ok("Filters applied.");
});

document.getElementById("analytics-export").addEventListener("click", () => {
  const rows = filteredEntries.map((row) => ({
    category: row.category,
    user_uid: row.uid,
    user_name: row.user_name,
    date: row.date_ms ? new Date(row.date_ms).toISOString() : "",
    amount: Number(row.amount || 0).toFixed(2),
    liters: Number(row.liters || 0).toFixed(2),
    odometer: row.odometer || "",
    mileage: row.mileage == null ? "" : Number(row.mileage).toFixed(3),
    notes: row.notes || ""
  }));

  downloadCsv("admin_user_analytics.csv", rows, [
    { key: "category", label: "Category" },
    { key: "user_uid", label: "User UID" },
    { key: "user_name", label: "User" },
    { key: "date", label: "Date" },
    { key: "amount", label: "Amount INR" },
    { key: "liters", label: "Liters" },
    { key: "odometer", label: "Odometer" },
    { key: "mileage", label: "Mileage" },
    { key: "notes", label: "Notes" }
  ]);

  status.ok("Analytics CSV exported.");
});

[userEl, categoryEl, fromEl, toEl].forEach((el) => {
  el.addEventListener("change", applyFilters);
  el.addEventListener("input", applyFilters);
});

ensureAdmin(async () => {
  try {
    await load();
  } catch (err) {
    console.error(err);
    status.error(`Failed to load analytics: ${err.message || err}`);
  }
});
