import {
  bindAdminLayout,
  collection,
  createStatus,
  db,
  doc,
  downloadCsv,
  ensureAdmin,
  fetchAdminDataset,
  formatDateTime,
  getDoc,
  getDocs,
  rowTime,
  serverTimestamp,
  setDoc
} from "./admin_common.js";
import { escapeHtml } from "./html_utils.js";

bindAdminLayout("server");
const status = createStatus("server-status");

const requestRateNode = document.getElementById("m-request-rate");
const errorRateNode = document.getElementById("m-error-rate");
const latencyNode = document.getElementById("m-query-latency");
const storageGrowthNode = document.getElementById("m-storage-growth");

const systemForm = document.getElementById("system-metrics-form");
const sparkForm = document.getElementById("spark-plan-form");
const severityEl = document.getElementById("log-severity");
const logList = document.getElementById("server-log-list");

let liveDataset = { users: [], fuelLogs: [], serviceLogs: [], otherCharges: [] };
let logs = [];
let queryLatencyAvg = 0;

const SETTINGS_MONITORING_DOC = doc(db, "admin_settings", "server_monitoring");
const SETTINGS_SPARK_DOC = doc(db, "admin_settings", "spark_plan");
const LS_MONITORING_KEY = "vehiwallet_admin_server_monitoring";
const LS_SPARK_KEY = "vehiwallet_admin_spark_plan";

const loadLiveMetrics = async () => {
  const t0 = performance.now();
  liveDataset = await fetchAdminDataset();
  const t1 = performance.now();
  queryLatencyAvg = Number((t1 - t0).toFixed(1));

  const mergedEntries = [
    ...liveDataset.fuelLogs.map((x) => ({ ...x, category: "fuel", amount: Number(x.fuel_total_cost || 0) })),
    ...liveDataset.serviceLogs.map((x) => ({ ...x, category: "service", amount: Number(x.amount || 0) })),
    ...liveDataset.otherCharges.map((x) => ({ ...x, category: "other", amount: Number(x.amount || 0) }))
  ];

  const oneHourAgo = Date.now() - (60 * 60 * 1000);
  const oneDayAgo = Date.now() - (24 * 60 * 60 * 1000);

  const inLastHour = mergedEntries.filter((x) => rowTime(x) >= oneHourAgo).length;
  requestRateNode.textContent = `${inLastHour} / hr`;

  // If server logs exist with status code, derive from it. Otherwise fallback to 0.
  const recentErrors = logs.filter((x) => {
    const code = Number(x.http_status || 0);
    return rowTime(x) >= oneDayAgo && code >= 400;
  }).length;

  const recentTotal = logs.filter((x) => rowTime(x) >= oneDayAgo).length;
  const errRate = recentTotal ? (recentErrors * 100) / recentTotal : 0;
  errorRateNode.textContent = `${errRate.toFixed(2)}%`;

  latencyNode.textContent = `${queryLatencyAvg.toFixed(1)} ms`;
  storageGrowthNode.textContent = String(mergedEntries.length);
};

const fillForm = (form, data = {}) => {
  [...form.elements].forEach((el) => {
    if (!el.name) return;
    const value = data?.[el.name];
    el.value = value == null ? "" : value;
  });
};

const formPayload = (form) => {
  const payload = {};
  [...form.elements].forEach((el) => {
    if (!el.name) return;
    if (el.value === "") {
      payload[el.name] = "";
      return;
    }
    const n = Number(el.value);
    payload[el.name] = Number.isFinite(n) ? n : el.value;
  });
  return payload;
};

const loadSettings = async () => {
  let monitoringData = {};
  let sparkData = {};
  try {
    const monitoringSnap = await getDoc(SETTINGS_MONITORING_DOC);
    monitoringData = monitoringSnap.exists() ? monitoringSnap.data() : {};
  } catch {
    try {
      monitoringData = JSON.parse(localStorage.getItem(LS_MONITORING_KEY) || "{}");
    } catch {
      monitoringData = {};
    }
  }
  try {
    const sparkSnap = await getDoc(SETTINGS_SPARK_DOC);
    sparkData = sparkSnap.exists() ? sparkSnap.data() : {};
  } catch {
    try {
      sparkData = JSON.parse(localStorage.getItem(LS_SPARK_KEY) || "{}");
    } catch {
      sparkData = {};
    }
  }

  fillForm(systemForm, monitoringData);
  fillForm(sparkForm, sparkData);
};

const saveForm = async (docRef, form, label) => {
  const payload = formPayload(form);
  try {
    await setDoc(docRef, { ...payload, updatedAt: serverTimestamp() }, { merge: true });
    status.ok(`${label} saved to Firestore.`);
    return;
  } catch {
    const key = docRef.id === "spark_plan" ? LS_SPARK_KEY : LS_MONITORING_KEY;
    localStorage.setItem(key, JSON.stringify(payload));
    status.ok(`${label} saved locally (Firestore permission not available).`);
  }
};

const loadLogs = async () => {
  try {
    const snap = await getDocs(collection(db, "server_logs"));
    logs = snap.docs.map((d) => ({ id: d.id, ...d.data() })).sort((a, b) => rowTime(b) - rowTime(a));
  } catch {
    logs = [];
  }

  const severity = severityEl.value;
  const filtered = logs.filter((item) => severity === "all" || String(item.severity || "").toLowerCase() === severity);

  const criticalCount = filtered.filter((x) => ["critical", "high"].includes(String(x.severity || "").toLowerCase())).length;
  const nonCriticalCount = filtered.length - criticalCount;

  if (!filtered.length) {
    logList.innerHTML = `<div class="admin-log-item">No logs available for selected severity.</div>`;
    return;
  }

  logList.innerHTML = `
    <div class="admin-log-item"><strong>Critical:</strong> ${criticalCount} | <strong>Non-critical:</strong> ${nonCriticalCount}</div>
    ${filtered.map((item) => {
      const sev = String(item.severity || "info").toUpperCase();
      return `
        <div class="admin-log-item">
          <div><strong>${escapeHtml(sev)}</strong> | ${escapeHtml(formatDateTime(item.createdAt || item.date || item.ts))}</div>
          <div>${escapeHtml(item.message || "No message")}</div>
          <div style="color:#667085;">${escapeHtml(item.endpoint || "")} ${escapeHtml(item.http_status || "")}</div>
        </div>
      `;
    }).join("")}
  `;
};

const exportSparkUsage = () => {
  const payload = formPayload(sparkForm);
  downloadCsv("spark_plan_usage.csv", [payload], [
    { key: "storage_limit_mb", label: "Storage Limit MB" },
    { key: "storage_used_mb", label: "Storage Used MB" },
    { key: "request_limit_day", label: "Request Limit/Day" },
    { key: "requests_used_day", label: "Requests Used/Day" },
    { key: "bandwidth_limit_gb", label: "Bandwidth Limit GB" },
    { key: "bandwidth_used_gb", label: "Bandwidth Used GB" }
  ]);
  status.ok("Spark usage CSV exported.");
};

const exportLogs = () => {
  const severity = severityEl.value;
  const rows = logs
    .filter((item) => severity === "all" || String(item.severity || "").toLowerCase() === severity)
    .map((item) => ({
      severity: item.severity || "",
      message: item.message || "",
      endpoint: item.endpoint || "",
      http_status: item.http_status || "",
      created_at: item.createdAt ? formatDateTime(item.createdAt) : ""
    }));

  downloadCsv("server_logs_filtered.csv", rows, [
    { key: "severity", label: "Severity" },
    { key: "message", label: "Message" },
    { key: "endpoint", label: "Endpoint" },
    { key: "http_status", label: "HTTP Status" },
    { key: "created_at", label: "Created At" }
  ]);
  status.ok("Server logs CSV exported.");
};

systemForm.addEventListener("submit", (e) => {
  e.preventDefault();
  saveForm(SETTINGS_MONITORING_DOC, systemForm, "System metrics")
    .catch((err) => status.error(`Save failed: ${err.message || err}`));
});

sparkForm.addEventListener("submit", (e) => {
  e.preventDefault();
  saveForm(SETTINGS_SPARK_DOC, sparkForm, "Spark limits")
    .catch((err) => status.error(`Save failed: ${err.message || err}`));
});

document.getElementById("spark-export").addEventListener("click", exportSparkUsage);
document.getElementById("server-refresh").addEventListener("click", () => {
  Promise.all([loadLiveMetrics(), loadLogs()])
    .then(() => status.ok("Live server analytics refreshed."))
    .catch((err) => status.error(`Refresh failed: ${err.message || err}`));
});

document.getElementById("logs-refresh").addEventListener("click", () => {
  loadLogs().then(() => status.ok("Logs refreshed.")).catch((err) => status.error(err.message || String(err)));
});

document.getElementById("logs-export").addEventListener("click", exportLogs);
severityEl.addEventListener("change", () => {
  loadLogs().catch((err) => status.error(err.message || String(err)));
});

ensureAdmin(async () => {
  try {
    status.ok("Loading server analytics...");
    await Promise.all([loadSettings(), loadLogs(), loadLiveMetrics()]);
    status.ok("Server analytics loaded.");
  } catch (err) {
    console.error(err);
    status.error(`Unable to load server analytics: ${err.message || err}`);
  }
});
