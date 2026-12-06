import { collection, getDocs, query, where } from "https://www.gstatic.com/firebasejs/10.11.1/firebase-firestore.js";
import { db } from "./firebase_client.js";
import { bindProfileAndLogout, bindShellMenu, money, requireUser } from "./session_utils.js";
import { escapeHtml } from "./html_utils.js";

bindShellMenu();
bindProfileAndLogout();

const ids = {
  fromDate: document.getElementById("from-date"),
  toDate: document.getElementById("to-date"),
  catFuel: document.getElementById("cat-fuel"),
  catService: document.getElementById("cat-service"),
  catOther: document.getElementById("cat-other"),
  preset30d: document.getElementById("preset-30d"),
  preset90d: document.getElementById("preset-90d"),
  preset1y: document.getElementById("preset-1y"),
  presetAll: document.getElementById("preset-all"),
  exportCsv: document.getElementById("export-csv"),
  kTotalExpense: document.getElementById("k-total-expense"),
  kFuelExpense: document.getElementById("k-fuel-expense"),
  kServiceExpense: document.getElementById("k-service-expense"),
  kOtherExpense: document.getElementById("k-other-expense"),
  kAvgMonthly: document.getElementById("k-avg-monthly"),
  kAvgMileage: document.getElementById("k-avg-mileage"),
  kCostPerKm: document.getElementById("k-cost-per-km"),
  kDistance: document.getElementById("k-distance"),
  kFuelFills: document.getElementById("k-fuel-fills"),
  kServices: document.getElementById("k-services"),
  cmpMonth: document.getElementById("cmp-month"),
  cmpYear: document.getElementById("cmp-year"),
  cmpRatio: document.getElementById("cmp-ratio"),
  alerts: document.getElementById("high-spend-alerts")
};

const chartCanvases = {
  monthlyExpense: document.getElementById("chart-monthly-expense"),
  yearlyExpense: document.getElementById("chart-yearly-expense"),
  mileage: document.getElementById("chart-mileage"),
  costPerKm: document.getElementById("chart-cost-per-km"),
  category: document.getElementById("chart-category")
};

const chartRefs = {
  monthlyExpense: null,
  yearlyExpense: null,
  mileage: null,
  costPerKm: null,
  category: null
};

const state = {
  userId: null,
  allFuel: [],
  allService: [],
  allOther: []
};

const safeNum = (v) => (Number.isFinite(Number(v)) ? Number(v) : 0);
const fmtDateInput = (d) => new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);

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
const monthKey = (ts) => {
  const d = new Date(ts);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}`;
};
const yearKey = (ts) => String(new Date(ts).getFullYear());

function parseRange() {
  const from = ids.fromDate.value ? new Date(`${ids.fromDate.value}T00:00:00`).getTime() : Number.NEGATIVE_INFINITY;
  const to = ids.toDate.value ? new Date(`${ids.toDate.value}T23:59:59`).getTime() : Number.POSITIVE_INFINITY;
  return { from, to };
}

function selectedCategories() {
  return {
    fuel: ids.catFuel.checked,
    service: ids.catService.checked,
    other: ids.catOther.checked
  };
}

const applyRange = (rows, range) => rows.filter((x) => {
  const t = toMillis(x);
  return t >= range.from && t <= range.to;
});

function monthsBetween(from, to) {
  if (!Number.isFinite(from) || !Number.isFinite(to) || to < from) return 1;
  const a = new Date(from);
  const b = new Date(to);
  return Math.max(1, (b.getFullYear() - a.getFullYear()) * 12 + (b.getMonth() - a.getMonth()) + 1);
}

function pctChange(current, previous) {
  if (!Number.isFinite(previous) || previous === 0) {
    if (!Number.isFinite(current) || current === 0) return "0.0%";
    return "New";
  }
  const p = ((current - previous) / previous) * 100;
  const sign = p > 0 ? "+" : "";
  return `${sign}${p.toFixed(1)}%`;
}

function computeAnalytics() {
  const range = parseRange();
  const cats = selectedCategories();

  const fuel = cats.fuel ? applyRange(state.allFuel, range) : [];
  const service = cats.service ? applyRange(state.allService, range) : [];
  const other = cats.other ? applyRange(state.allOther, range) : [];

  const fuelExpense = fuel.reduce((s, x) => s + safeNum(x.fuel_total_cost), 0);
  const serviceExpense = service.reduce((s, x) => s + safeNum(x.amount), 0);
  const otherExpense = other.reduce((s, x) => s + safeNum(x.amount), 0);
  const totalExpense = fuelExpense + serviceExpense + otherExpense;

  const sortedFuel = [...fuel]
    .map((x) => ({ ...x, odometer_reading: safeNum(x.odometer_reading), t: toMillis(x) }))
    .filter((x) => x.odometer_reading > 0)
    .sort((a, b) => a.t - b.t);

  const totalDistance = sortedFuel.length >= 2
    ? Math.max(0, sortedFuel[sortedFuel.length - 1].odometer_reading - sortedFuel[0].odometer_reading)
    : 0;

  const mileageRows = fuel.map((x) => safeNum(x.mileage_value)).filter((x) => x > 0);
  const avgMileage = mileageRows.length ? mileageRows.reduce((a, b) => a + b, 0) / mileageRows.length : null;
  const costPerKm = totalDistance > 0 ? totalExpense / totalDistance : null;

  const monthCount = monthsBetween(
    Number.isFinite(range.from) ? range.from : Math.min(...[...fuel, ...service, ...other].map(toMillis).filter((x) => x > 0), Date.now()),
    Number.isFinite(range.to) ? range.to : Date.now()
  );

  return {
    range,
    cats,
    fuel,
    service,
    other,
    fuelExpense,
    serviceExpense,
    otherExpense,
    totalExpense,
    totalDistance,
    avgMileage,
    costPerKm,
    avgMonthlyExpense: totalExpense / monthCount,
    fuelFillCount: fuel.length,
    serviceCount: service.length
  };
}

function buildMonthlyExpenseTrend(model) {
  const buckets = new Map();
  [...model.fuel, ...model.service, ...model.other].forEach((row) => {
    const t = toMillis(row);
    if (!t) return;
    const key = monthKey(t);
    if (!buckets.has(key)) {
      const d = new Date(t);
      buckets.set(key, { label: d.toLocaleString("en-IN", { month: "short", year: "2-digit" }), value: 0 });
    }
    buckets.get(key).value += safeNum(row.fuel_total_cost) + safeNum(row.amount);
  });
  return [...buckets.entries()].sort((a, b) => a[0].localeCompare(b[0])).map(([, v]) => v);
}

function buildYearlyExpenseTrend(model) {
  const buckets = new Map();
  [...model.fuel, ...model.service, ...model.other].forEach((row) => {
    const t = toMillis(row);
    if (!t) return;
    const key = yearKey(t);
    if (!buckets.has(key)) buckets.set(key, { label: key, value: 0 });
    buckets.get(key).value += safeNum(row.fuel_total_cost) + safeNum(row.amount);
  });
  return [...buckets.entries()].sort((a, b) => a[0].localeCompare(b[0])).map(([, v]) => v);
}

function buildMileageTrend(model) {
  const buckets = new Map();
  model.fuel.forEach((row) => {
    const t = toMillis(row);
    const mileage = safeNum(row.mileage_value);
    if (!t || !mileage) return;
    const key = monthKey(t);
    if (!buckets.has(key)) {
      const d = new Date(t);
      buckets.set(key, { label: d.toLocaleString("en-IN", { month: "short", year: "2-digit" }), total: 0, count: 0 });
    }
    const b = buckets.get(key);
    b.total += mileage;
    b.count += 1;
  });
  return [...buckets.entries()].sort((a, b) => a[0].localeCompare(b[0])).map(([, v]) => ({
    label: v.label,
    value: v.count ? v.total / v.count : 0
  }));
}

function buildCostPerKmTrend(model) {
  const buckets = new Map();
  const ensureBucket = (t) => {
    const key = monthKey(t);
    if (!buckets.has(key)) {
      const d = new Date(t);
      buckets.set(key, { label: d.toLocaleString("en-IN", { month: "short", year: "2-digit" }), cost: 0, minOdo: null, maxOdo: null });
    }
    return buckets.get(key);
  };

  model.fuel.forEach((row) => {
    const t = toMillis(row);
    if (!t) return;
    const b = ensureBucket(t);
    b.cost += safeNum(row.fuel_total_cost);
    const odo = safeNum(row.odometer_reading);
    if (odo > 0) {
      b.minOdo = b.minOdo === null ? odo : Math.min(b.minOdo, odo);
      b.maxOdo = b.maxOdo === null ? odo : Math.max(b.maxOdo, odo);
    }
  });

  model.service.forEach((row) => {
    const t = toMillis(row);
    if (!t) return;
    ensureBucket(t).cost += safeNum(row.amount);
  });

  model.other.forEach((row) => {
    const t = toMillis(row);
    if (!t) return;
    ensureBucket(t).cost += safeNum(row.amount);
  });

  return [...buckets.entries()].sort((a, b) => a[0].localeCompare(b[0])).map(([, v]) => {
    const distance = v.minOdo !== null && v.maxOdo !== null ? Math.max(0, v.maxOdo - v.minOdo) : 0;
    return { label: v.label, value: distance > 0 ? v.cost / distance : 0 };
  });
}

function destroyChart(key) {
  if (chartRefs[key]) {
    chartRefs[key].destroy();
    chartRefs[key] = null;
  }
}

function renderChart(key, cfg) {
  destroyChart(key);
  const canvas = chartCanvases[key];
  if (!canvas || typeof window.Chart === "undefined") return;
  chartRefs[key] = new window.Chart(canvas, cfg);
}

function renderKpis(model) {
  ids.kTotalExpense.textContent = money(model.totalExpense);
  ids.kFuelExpense.textContent = money(model.fuelExpense);
  ids.kServiceExpense.textContent = money(model.serviceExpense);
  ids.kOtherExpense.textContent = money(model.otherExpense);
  ids.kAvgMonthly.textContent = money(model.avgMonthlyExpense);
  ids.kAvgMileage.textContent = model.avgMileage ? `${model.avgMileage.toFixed(2)} km/L` : "NA";
  ids.kCostPerKm.textContent = model.costPerKm ? `${money(model.costPerKm)} / km` : "NA";
  ids.kDistance.textContent = `${model.totalDistance.toFixed(0)} km`;
  ids.kFuelFills.textContent = String(model.fuelFillCount);
  ids.kServices.textContent = String(model.serviceCount);
}

function renderComparisons(model) {
  const now = new Date();
  const thisMonthStart = new Date(now.getFullYear(), now.getMonth(), 1).getTime();
  const lastMonthStart = new Date(now.getFullYear(), now.getMonth() - 1, 1).getTime();
  const lastMonthEnd = new Date(now.getFullYear(), now.getMonth(), 0, 23, 59, 59).getTime();
  const thisYearStart = new Date(now.getFullYear(), 0, 1).getTime();
  const lastYearStart = new Date(now.getFullYear() - 1, 0, 1).getTime();
  const lastYearEnd = new Date(now.getFullYear() - 1, 11, 31, 23, 59, 59).getTime();

  const inRange = (row, start, end) => {
    const t = toMillis(row);
    return t >= start && t <= end;
  };

  const rows = [
    ...(model.cats.fuel ? state.allFuel : []),
    ...(model.cats.service ? state.allService : []),
    ...(model.cats.other ? state.allOther : [])
  ];
  const amountOf = (x) => safeNum(x.fuel_total_cost) + safeNum(x.amount);

  const thisMonth = rows.filter((x) => inRange(x, thisMonthStart, Date.now())).reduce((s, x) => s + amountOf(x), 0);
  const lastMonth = rows.filter((x) => inRange(x, lastMonthStart, lastMonthEnd)).reduce((s, x) => s + amountOf(x), 0);
  const thisYear = rows.filter((x) => inRange(x, thisYearStart, Date.now())).reduce((s, x) => s + amountOf(x), 0);
  const lastYear = rows.filter((x) => inRange(x, lastYearStart, lastYearEnd)).reduce((s, x) => s + amountOf(x), 0);

  ids.cmpMonth.textContent = `${money(thisMonth)} vs ${money(lastMonth)} (${pctChange(thisMonth, lastMonth)})`;
  ids.cmpYear.textContent = `${money(thisYear)} vs ${money(lastYear)} (${pctChange(thisYear, lastYear)})`;
  ids.cmpRatio.textContent = model.serviceExpense > 0 ? `${(model.fuelExpense / model.serviceExpense).toFixed(2)} : 1` : "NA";
}

function renderAlerts(model) {
  ids.alerts.innerHTML = "";
  const monthly = buildMonthlyExpenseTrend(model);
  if (!monthly.length) {
    ids.alerts.innerHTML = `<div class="empty-state">No alerts for selected range.</div>`;
    return;
  }
  const values = monthly.map((x) => x.value);
  const avg = values.reduce((a, b) => a + b, 0) / values.length;
  const threshold = avg * 1.4;
  const hot = monthly.filter((x) => x.value > threshold).slice(-6);
  if (!hot.length) {
    ids.alerts.innerHTML = `<div class="empty-state">No high spend alerts in selected range.</div>`;
    return;
  }
  hot.forEach((x) => {
    const row = document.createElement("div");
    row.className = "entry";
    row.innerHTML = `
      <h3>${escapeHtml(x.label)}</h3>
      <div class="entry-grid">
        <span><strong>Spend</strong> ${money(x.value)}</span>
        <span><strong>Alert</strong> Above expected monthly average</span>
      </div>
    `;
    ids.alerts.appendChild(row);
  });
}

function renderCharts(model) {
  const monthlyExpense = buildMonthlyExpenseTrend(model);
  const yearlyExpense = buildYearlyExpenseTrend(model);
  const mileage = buildMileageTrend(model);
  const costPerKm = buildCostPerKmTrend(model);
  const categoryData = [
    { label: "Fuel", value: model.fuelExpense },
    { label: "Service", value: model.serviceExpense },
    { label: "Other", value: model.otherExpense }
  ];

  const commonLine = {
    tension: 0.3,
    borderWidth: 2,
    pointRadius: 3,
    fill: true
  };

  renderChart("monthlyExpense", {
    type: "line",
    data: {
      labels: monthlyExpense.map((x) => x.label),
      datasets: [{
        label: "Monthly Expense",
        data: monthlyExpense.map((x) => x.value),
        borderColor: "#0e6e6a",
        backgroundColor: "rgba(14,110,106,0.18)",
        ...commonLine
      }]
    },
    options: { plugins: { legend: { display: false } }, scales: { y: { beginAtZero: true } } }
  });

  renderChart("yearlyExpense", {
    type: "bar",
    data: {
      labels: yearlyExpense.map((x) => x.label),
      datasets: [{
        label: "Yearly Expense",
        data: yearlyExpense.map((x) => x.value),
        backgroundColor: ["#0e6e6a", "#1f8f89", "#3aa8a0", "#67bdb7"]
      }]
    },
    options: { plugins: { legend: { display: false } }, scales: { y: { beginAtZero: true } } }
  });

  renderChart("mileage", {
    type: "line",
    data: {
      labels: mileage.map((x) => x.label),
      datasets: [{
        label: "Mileage (km/L)",
        data: mileage.map((x) => x.value),
        borderColor: "#ff8b3d",
        backgroundColor: "rgba(255,139,61,0.18)",
        ...commonLine
      }]
    },
    options: { plugins: { legend: { display: false } }, scales: { y: { beginAtZero: true } } }
  });

  renderChart("costPerKm", {
    type: "line",
    data: {
      labels: costPerKm.map((x) => x.label),
      datasets: [{
        label: "Cost per km",
        data: costPerKm.map((x) => x.value),
        borderColor: "#34495e",
        backgroundColor: "rgba(52,73,94,0.16)",
        ...commonLine
      }]
    },
    options: { plugins: { legend: { display: false } }, scales: { y: { beginAtZero: true } } }
  });

  renderChart("category", {
    type: "pie",
    data: {
      labels: categoryData.map((x) => x.label),
      datasets: [{
        data: categoryData.map((x) => x.value),
        backgroundColor: ["#0e6e6a", "#ff8b3d", "#8f6a4c"]
      }]
    },
    options: { plugins: { legend: { position: "bottom" } } }
  });
}

function renderAll() {
  const model = computeAnalytics();
  renderKpis(model);
  renderComparisons(model);
  renderAlerts(model);
  renderCharts(model);
}

function setPreset(days) {
  const end = new Date();
  const start = new Date(end);
  start.setDate(end.getDate() - days);
  ids.fromDate.value = fmtDateInput(start);
  ids.toDate.value = fmtDateInput(end);
  renderAll();
}

function setAllTime() {
  const allRows = [...state.allFuel, ...state.allService, ...state.allOther];
  const times = allRows.map(toMillis).filter((x) => x > 0);
  if (!times.length) {
    ids.fromDate.value = "";
    ids.toDate.value = "";
    renderAll();
    return;
  }
  ids.fromDate.value = fmtDateInput(new Date(Math.min(...times)));
  ids.toDate.value = fmtDateInput(new Date(Math.max(...times)));
  renderAll();
}

function csvEscape(v) {
  const s = String(v ?? "");
  if (s.includes(",") || s.includes("\"") || s.includes("\n")) return `"${s.replace(/"/g, '""')}"`;
  return s;
}

function exportCsv() {
  const model = computeAnalytics();
  const rows = [
    ["metric", "value"],
    ["total_expense", model.totalExpense.toFixed(2)],
    ["fuel_expense", model.fuelExpense.toFixed(2)],
    ["service_expense", model.serviceExpense.toFixed(2)],
    ["other_expense", model.otherExpense.toFixed(2)],
    ["avg_monthly_expense", model.avgMonthlyExpense.toFixed(2)],
    ["avg_mileage", model.avgMileage ? model.avgMileage.toFixed(3) : "NA"],
    ["cost_per_km", model.costPerKm ? model.costPerKm.toFixed(3) : "NA"],
    ["total_distance_km", model.totalDistance.toFixed(2)],
    ["fuel_fills", model.fuelFillCount],
    ["service_count", model.serviceCount],
    [],
    ["section", "type", "timestamp", "amount", "odometer", "mileage", "details"]
  ];

  const pushRow = (type, item, amount, odometer = "", mileage = "", details = "") => {
    rows.push([
      "entries",
      type,
      new Date(toMillis(item)).toISOString(),
      Number(amount).toFixed(2),
      odometer,
      mileage,
      details
    ]);
  };

  model.fuel.forEach((x) => pushRow("fuel", x, safeNum(x.fuel_total_cost), safeNum(x.odometer_reading), safeNum(x.mileage_value) || "", x.location || ""));
  model.service.forEach((x) => pushRow("service", x, safeNum(x.amount), safeNum(x.odometer), "", x.station_name || ""));
  model.other.forEach((x) => pushRow("other", x, safeNum(x.amount), "", "", x.category_name || ""));

  const csv = rows.map((r) => r.map(csvEscape).join(",")).join("\n");
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = `vehiwallet_analytics_${ids.fromDate.value || "start"}_to_${ids.toDate.value || "end"}.csv`;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

function bindEvents() {
  [ids.fromDate, ids.toDate, ids.catFuel, ids.catService, ids.catOther].forEach((el) => {
    el.addEventListener("change", () => {
      if (!ids.catFuel.checked && !ids.catService.checked && !ids.catOther.checked) {
        ids.catFuel.checked = true;
      }
      renderAll();
    });
  });

  ids.preset30d.addEventListener("click", () => setPreset(30));
  ids.preset90d.addEventListener("click", () => setPreset(90));
  ids.preset1y.addEventListener("click", () => setPreset(365));
  ids.presetAll.addEventListener("click", setAllTime);
  ids.exportCsv.addEventListener("click", exportCsv);
}

async function fetchUserDocs(collectionName, uid) {
  try {
    const snap = await getDocs(query(collection(db, collectionName), where("uid", "==", uid)));
    return snap.docs.map((d) => d.data());
  } catch {
    try {
      const all = await getDocs(collection(db, collectionName));
      return all.docs.map((d) => d.data()).filter((x) => x?.uid === uid);
    } catch {
      return [];
    }
  }
}

requireUser(async ({ user }) => {
  state.userId = user.uid;
  bindEvents();
  const [fuel, service, other] = await Promise.all([
    fetchUserDocs("fuel_logs", user.uid),
    fetchUserDocs("service_logs", user.uid),
    fetchUserDocs("other_charges", user.uid)
  ]);
  state.allFuel = fuel;
  state.allService = service;
  state.allOther = other;
  setAllTime();
});
