import { collection, getDocs, query, where } from "https://www.gstatic.com/firebasejs/10.11.1/firebase-firestore.js";
import { db } from "./firebase_client.js";
import { bindProfileAndLogout, bindShellMenu, money, requireUser } from "./session_utils.js";

bindShellMenu();
bindProfileAndLogout();

const ids = {
  fuelMonth: document.getElementById("a-fuel-month"),
  fuelYear: document.getElementById("a-fuel-year"),
  service: document.getElementById("a-service"),
  other: document.getElementById("a-other"),
  mileage: document.getElementById("a-mileage"),
  expenseTrend: document.getElementById("expense-trend"),
  mileageTrend: document.getElementById("mileage-trend")
};

const toDate = (entry) => (entry?.date?.seconds ? new Date(entry.date.seconds * 1000) : new Date(0));

function monthKey(date) {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}`;
}

function renderBars(container, points, formatter = (v) => v.toFixed(1)) {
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
      <span>${point.label}</span>
      <div class="trend-bar-wrap"><div class="trend-bar" style="width:${Math.max(6, (point.value / max) * 100)}%"></div></div>
      <strong>${formatter(point.value)}</strong>
    `;
    container.appendChild(row);
  });
}

requireUser(async ({ user }) => {
  const [fuelSnap, serviceSnap, otherSnap] = await Promise.all([
    getDocs(query(collection(db, "fuel_logs"), where("uid", "==", user.uid))),
    getDocs(query(collection(db, "service_logs"), where("uid", "==", user.uid))),
    getDocs(query(collection(db, "other_charges"), where("uid", "==", user.uid)))
  ]);

  const fuel = fuelSnap.docs.map((d) => d.data());
  const service = serviceSnap.docs.map((d) => d.data());
  const other = otherSnap.docs.map((d) => d.data());

  const now = new Date();
  const startOfMonth = new Date(now.getFullYear(), now.getMonth(), 1);
  const startOfYear = new Date(now.getFullYear(), 0, 1);

  const fuelMonth = fuel.filter((x) => toDate(x) >= startOfMonth).reduce((s, x) => s + Number(x.fuel_total_cost || 0), 0);
  const fuelYear = fuel.filter((x) => toDate(x) >= startOfYear).reduce((s, x) => s + Number(x.fuel_total_cost || 0), 0);
  const serviceTotal = service.reduce((s, x) => s + Number(x.amount || 0), 0);
  const otherTotal = other.reduce((s, x) => s + Number(x.amount || 0), 0);

  const mileageRows = fuel.map((x) => Number(x.mileage_value)).filter((x) => Number.isFinite(x));
  const avgMileage = mileageRows.length ? mileageRows.reduce((a, b) => a + b, 0) / mileageRows.length : null;

  ids.fuelMonth.textContent = money(fuelMonth);
  ids.fuelYear.textContent = money(fuelYear);
  ids.service.textContent = money(serviceTotal);
  ids.other.textContent = money(otherTotal);
  ids.mileage.textContent = avgMileage ? `${avgMileage.toFixed(2)} km/L` : "NA";

  const monthBuckets = new Map();
  for (let i = 5; i >= 0; i--) {
    const d = new Date(now.getFullYear(), now.getMonth() - i, 1);
    monthBuckets.set(monthKey(d), { label: d.toLocaleString("en-IN", { month: "short" }), expense: 0, mileageTotal: 0, mileageCount: 0 });
  }

  fuel.forEach((row) => {
    const key = monthKey(toDate(row));
    if (!monthBuckets.has(key)) return;
    const bucket = monthBuckets.get(key);
    bucket.expense += Number(row.fuel_total_cost || 0);
    if (Number.isFinite(Number(row.mileage_value))) {
      bucket.mileageTotal += Number(row.mileage_value);
      bucket.mileageCount += 1;
    }
  });

  service.forEach((row) => {
    const key = monthKey(toDate(row));
    if (monthBuckets.has(key)) monthBuckets.get(key).expense += Number(row.amount || 0);
  });

  other.forEach((row) => {
    const key = monthKey(toDate(row));
    if (monthBuckets.has(key)) monthBuckets.get(key).expense += Number(row.amount || 0);
  });

  const expenseTrend = [...monthBuckets.values()].map((x) => ({ label: x.label, value: x.expense }));
  const mileageTrend = [...monthBuckets.values()].map((x) => ({ label: x.label, value: x.mileageCount ? x.mileageTotal / x.mileageCount : 0 }));

  renderBars(ids.expenseTrend, expenseTrend, (v) => money(v));
  renderBars(ids.mileageTrend, mileageTrend, (v) => `${v.toFixed(2)} km/L`);
});

