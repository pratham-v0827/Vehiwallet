import { collection, getDocs, query, where } from "https://www.gstatic.com/firebasejs/10.11.1/firebase-firestore.js";
import { db } from "./firebase_client.js";
import { bindProfileAndLogout, bindShellMenu, money, requireUser } from "./session_utils.js";
import { escapeHtml } from "./html_utils.js";
import { averageOf, finiteOrNull } from "./number_utils.js";

bindShellMenu();
bindProfileAndLogout();

const sumFuel = document.getElementById("sum-fuel");
const sumService = document.getElementById("sum-service");
const sumOther = document.getElementById("sum-other");
const sumTotal = document.getElementById("sum-total");
const sumMileageLatest = document.getElementById("sum-mileage-latest");
const sumMileageAvg = document.getElementById("sum-mileage-avg");
const countFuel = document.getElementById("count-fuel");
const countService = document.getElementById("count-service");
const countOther = document.getElementById("count-other");
const lastMeter = document.getElementById("last-meter");
const recentActivity = document.getElementById("recent-activity");
const recentActivityNote = document.getElementById("recent-activity-note");
const periodSelect = document.getElementById("period-select");
const dashExpenseTrend = document.getElementById("dash-expense-trend");
const dashMileageTrend = document.getElementById("dash-mileage-trend");

let state = { fuelLogs: [], serviceLogs: [], otherLogs: [] };
let uiFillupsDisplayLimit = 20;

const clampFillupsLimit = (value) => {
  const n = Number(value);
  if (!Number.isFinite(n)) return 20;
  if (n < 10) return 10;
  if (n > 50) return 50;
  return [10, 20, 30, 50].includes(n) ? n : 20;
};

const toEpoch = (value) => {
  if (!value) return 0;
  if (typeof value === "number") return value;
  if (typeof value === "string") {
    const parsed = Date.parse(value);
    return Number.isFinite(parsed) ? parsed : 0;
  }
  if (value?.seconds) return value.seconds * 1000;
  if (typeof value?.toDate === "function") return value.toDate().getTime();
  return 0;
};

const toMillis = (entry) => toEpoch(entry?.date) || toEpoch(entry?.createdAt);

function inSelectedPeriod(entry, period) {
  const t = toMillis(entry);
  if (!t) return period === "all";
  const d = new Date(t);
  const now = new Date();
  if (period === "month") {
    return d.getFullYear() === now.getFullYear() && d.getMonth() === now.getMonth();
  }
  if (period === "year") {
    return d.getFullYear() === now.getFullYear();
  }
  return true;
}

function formatActivity(item) {
  if (item.type === "fuel") {
    const meterLevel = finiteOrNull(item.data.meter_level);
    const meter = meterLevel !== null ? ` | Meter ${meterLevel}` : "";
    const mileageValue = finiteOrNull(item.data.mileage_value);
    const mileage = mileageValue !== null ? ` | ${mileageValue.toFixed(2)} km/L` : " | NA";
    return `Fuel | ${money(item.data.fuel_total_cost)}${meter}${mileage}`;
  }
  if (item.type === "service") {
    return `Service | ${money(item.data.amount)} | ${escapeHtml(item.data.station_name || "Station")}`;
  }
  return `Other | ${money(item.data.amount)} | ${escapeHtml(item.data.category_name || "Charge")}`;
}

function render() {
  const period = periodSelect.value;
  const fuel = state.fuelLogs.filter((x) => inSelectedPeriod(x, period));
  const service = state.serviceLogs.filter((x) => inSelectedPeriod(x, period));
  const other = state.otherLogs.filter((x) => inSelectedPeriod(x, period));

  const fuelTotal = fuel.reduce((s, x) => s + Number(x.fuel_total_cost || 0), 0);
  const serviceTotal = service.reduce((s, x) => s + Number(x.amount || 0), 0);
  const otherTotal = other.reduce((s, x) => s + Number(x.amount || 0), 0);
  const total = fuelTotal + serviceTotal + otherTotal;

  // A fill-up without a computed mileage (partial fill, first fill, missing odometer) has
  // mileage_value null: it is "not available", not 0 km/L.
  const averageMileage = averageOf(fuel.map((x) => x.mileage_value));

  const sortedFuel = [...fuel].sort((a, b) => toMillis(b) - toMillis(a));
  const latestMileageRow = sortedFuel.find((x) => finiteOrNull(x.mileage_value) !== null);

  sumFuel.textContent = money(fuelTotal);
  sumService.textContent = money(serviceTotal);
  sumOther.textContent = money(otherTotal);
  sumTotal.textContent = money(total);
  sumMileageLatest.textContent = latestMileageRow ? `${finiteOrNull(latestMileageRow.mileage_value).toFixed(2)} km/L` : "NA";
  sumMileageAvg.textContent = averageMileage !== null ? `${averageMileage.toFixed(2)} km/L` : "NA";

  countFuel.textContent = String(fuel.length);
  countService.textContent = String(service.length);
  countOther.textContent = String(other.length);
  const latestMeter = sortedFuel.find((x) => finiteOrNull(x.meter_level) !== null);
  lastMeter.textContent = latestMeter ? String(finiteOrNull(latestMeter.meter_level)) : "NA";

  const limit = clampFillupsLimit(uiFillupsDisplayLimit);
  if (recentActivityNote) {
    recentActivityNote.textContent = `Last ${limit} entries across fuel, service, and other charges.`;
  }

  const combined = [
    ...fuel.map((d) => ({ type: "fuel", data: d, t: toMillis(d) })),
    ...service.map((d) => ({ type: "service", data: d, t: toMillis(d) })),
    ...other.map((d) => ({ type: "other", data: d, t: toMillis(d) }))
  ].sort((a, b) => b.t - a.t).slice(0, limit);

  recentActivity.innerHTML = "";
  if (!combined.length) {
    recentActivity.innerHTML = `<div class="empty-state">No activity in selected period.</div>`;
    return;
  }

  combined.forEach((item) => {
    const dt = item.t ? new Date(item.t).toLocaleString() : "—";
    const row = document.createElement("div");
    row.className = "entry";
    row.innerHTML = `
      <h3>${item.type.charAt(0).toUpperCase() + item.type.slice(1)} Entry</h3>
      <div class="entry-grid">
        <span><strong>Time</strong> ${dt}</span>
        <span><strong>Details</strong> ${formatActivity(item)}</span>
      </div>
    `;
    recentActivity.appendChild(row);
  });

  renderDashboardTrends(state.fuelLogs, state.serviceLogs, state.otherLogs);
}

function renderTrendBars(container, points, formatter) {
  container.innerHTML = "";
  if (!points.length) {
    container.innerHTML = `<div class="empty-state">No data available.</div>`;
    return;
  }
  const max = Math.max(...points.map((p) => p.value), 1);
  points.forEach((point) => {
    const row = document.createElement("div");
    row.className = "trend-row";
    row.innerHTML = `
      <span>${escapeHtml(point.label)}</span>
      <div class="trend-bar-wrap"><div class="trend-bar" style="width:${Math.max(6, (point.value / max) * 100)}%"></div></div>
      <strong>${formatter(point.value)}</strong>
    `;
    container.appendChild(row);
  });
}

function renderDashboardTrends(fuelLogs, serviceLogs, otherLogs) {
  const now = new Date();
  const monthBuckets = new Map();
  for (let i = 5; i >= 0; i--) {
    const d = new Date(now.getFullYear(), now.getMonth() - i, 1);
    const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}`;
    monthBuckets.set(key, {
      label: d.toLocaleString("en-IN", { month: "short" }),
      expense: 0,
      mileageTotal: 0,
      mileageCount: 0
    });
  }

  const keyFromEntry = (entry) => {
    const ms = toMillis(entry);
    if (!ms) return "";
    const d = new Date(ms);
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}`;
  };

  fuelLogs.forEach((row) => {
    const key = keyFromEntry(row);
    if (!monthBuckets.has(key)) return;
    const bucket = monthBuckets.get(key);
    bucket.expense += Number(row.fuel_total_cost || 0);
    const mileage = finiteOrNull(row.mileage_value);
    if (mileage !== null) {
      bucket.mileageTotal += mileage;
      bucket.mileageCount += 1;
    }
  });

  serviceLogs.forEach((row) => {
    const key = keyFromEntry(row);
    if (!monthBuckets.has(key)) return;
    monthBuckets.get(key).expense += Number(row.amount || 0);
  });

  otherLogs.forEach((row) => {
    const key = keyFromEntry(row);
    if (!monthBuckets.has(key)) return;
    monthBuckets.get(key).expense += Number(row.amount || 0);
  });

  const expenseTrend = [...monthBuckets.values()].map((x) => ({ label: x.label, value: x.expense }));
  const mileageTrend = [...monthBuckets.values()].map((x) => ({
    label: x.label,
    value: x.mileageCount ? x.mileageTotal / x.mileageCount : 0
  }));

  renderTrendBars(dashExpenseTrend, expenseTrend, (v) => money(v));
  renderTrendBars(dashMileageTrend, mileageTrend, (v) => `${v.toFixed(2)} km/L`);
}

async function loadSummary(uid) {
  const fetchUserDocs = async (collectionName) => {
    try {
      const scoped = await getDocs(query(collection(db, collectionName), where("uid", "==", uid)));
      return scoped.docs.map((d) => d.data());
    } catch (err) {
      console.warn(`Scoped query failed for ${collectionName}. Falling back to client filtering.`, err);
      try {
        const all = await getDocs(collection(db, collectionName));
        return all.docs.map((d) => d.data()).filter((row) => row?.uid === uid);
      } catch (fallbackErr) {
        console.warn(`Fallback read failed for ${collectionName}. Returning empty list.`, fallbackErr);
        return [];
      }
    }
  };

  const [fuelLogs, serviceLogs, otherLogs] = await Promise.all([
    fetchUserDocs("fuel_logs"),
    fetchUserDocs("service_logs"),
    fetchUserDocs("other_charges")
  ]);

  state = { fuelLogs, serviceLogs, otherLogs };
  render();
}

periodSelect.addEventListener("change", render);

requireUser(async ({ user, profile }) => {
  uiFillupsDisplayLimit = clampFillupsLimit(profile?.ui_fillups_display_limit);
  try {
    await loadSummary(user.uid);
  } catch (err) {
    console.error("Dashboard load failed.", err);
    state = { fuelLogs: [], serviceLogs: [], otherLogs: [] };
    render();
    recentActivity.innerHTML = `<div class="empty-state">Could not load dashboard data. Please refresh.</div>`;
  }
});
