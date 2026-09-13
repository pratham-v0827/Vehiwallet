import {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  serverTimestamp,
  setDoc,
  updateDoc
} from "https://www.gstatic.com/firebasejs/10.11.1/firebase-firestore.js";
import { onAuthStateChanged, signOut } from "https://www.gstatic.com/firebasejs/10.11.1/firebase-auth.js";
import { ADMIN_UID, auth, db } from "./firebase_client.js";

export { auth, db, serverTimestamp, setDoc, updateDoc, deleteDoc, doc, getDoc, getDocs, collection };

export const ADMIN_PAGES = [
  { id: "dashboard", href: "admin.html", label: "Dashboard" },
  { id: "users", href: "admin_users.html", label: "User Management" },
  { id: "analytics", href: "admin_user_analytics.html", label: "User Analytics" },
  { id: "data", href: "admin_data.html", label: "Data Management" },
  { id: "app", href: "admin_app_analytics.html", label: "App Analytics" },
  { id: "server", href: "admin_server.html", label: "Server Analytics" }
];

export const money = (value) => {
  const amount = Number(value || 0);
  return Number.isFinite(amount)
    ? amount.toLocaleString("en-IN", { style: "currency", currency: "INR", minimumFractionDigits: 2 })
    : "INR 0.00";
};

export const toMillis = (value) => {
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

export const rowTime = (row) => toMillis(row?.date) || toMillis(row?.createdAt) || toMillis(row?.updatedAt);

export const formatDateTime = (value) => {
  const t = toMillis(value);
  if (!t) return "—";
  return new Date(t).toLocaleString();
};

export const parseDateInputToRange = (fromDate, toDate) => {
  const from = fromDate ? new Date(`${fromDate}T00:00:00`).getTime() : 0;
  const to = toDate ? new Date(`${toDate}T23:59:59.999`).getTime() : Number.MAX_SAFE_INTEGER;
  return { from, to };
};

export const inRange = (timeMs, fromMs, toMs) => timeMs >= fromMs && timeMs <= toMs;

export const csvEscape = (value) => {
  const raw = value == null ? "" : String(value);
  if (raw.includes(",") || raw.includes("\n") || raw.includes('"')) {
    return `"${raw.replaceAll('"', '""')}"`;
  }
  return raw;
};

export const downloadCsv = (filename, rows, columns) => {
  const header = columns.map((c) => csvEscape(c.label)).join(",");
  const lines = rows.map((row) => columns.map((c) => csvEscape(row[c.key])).join(","));
  const csv = [header, ...lines].join("\n");
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
};

export const setRangePreset = (fromEl, toEl, preset) => {
  const now = new Date();
  const to = now.toISOString().slice(0, 10);
  if (preset === "all") {
    fromEl.value = "";
    toEl.value = "";
    return;
  }
  const days = preset === "7d" ? 7 : preset === "30d" ? 30 : preset === "90d" ? 90 : 365;
  const fromDate = new Date(now.getTime() - days * 24 * 60 * 60 * 1000);
  fromEl.value = fromDate.toISOString().slice(0, 10);
  toEl.value = to;
};

export const createStatus = (id) => {
  const node = document.getElementById(id);
  return {
    ok(msg) {
      if (!node) return;
      node.textContent = msg;
      node.classList.remove("error");
      node.classList.add("ok");
      node.style.display = "block";
    },
    error(msg) {
      if (!node) return;
      node.textContent = msg;
      node.classList.remove("ok");
      node.classList.add("error");
      node.style.display = "block";
    }
  };
};

export const fetchCollectionRows = async (name) => {
  const snap = await getDocs(collection(db, name));
  return snap.docs.map((d) => ({ id: d.id, ...d.data() }));
};

export const fetchAdminDataset = async () => {
  const [users, fuelLogs, serviceLogs, otherCharges] = await Promise.all([
    fetchCollectionRows("users"),
    fetchCollectionRows("fuel_logs"),
    fetchCollectionRows("service_logs"),
    fetchCollectionRows("other_charges")
  ]);
  return { users, fuelLogs, serviceLogs, otherCharges };
};

export const userName = (user) => {
  const first = String(user?.first_name || "").trim();
  const last = String(user?.last_name || "").trim();
  const full = `${first} ${last}`.trim();
  return full || user?.display_name || user?.email || "Unknown User";
};

export const ensureAdmin = (onReady) => {
  onAuthStateChanged(auth, async (user) => {
    if (!user) {
      window.location.href = "user_auth.html";
      return;
    }
    if (user.uid !== ADMIN_UID) {
      await signOut(auth);
      window.location.href = "user_auth.html?restricted=1";
      return;
    }
    onReady(user);
  });
};

export const bindAdminLayout = (activeId) => {
  const nav = document.getElementById("admin-nav-links");
  if (nav) {
    nav.innerHTML = ADMIN_PAGES.map((p) => `
      <a href="${p.href}" class="${p.id === activeId ? "active" : ""}">${p.label}</a>
    `).join("");
  }

  const titleNode = document.getElementById("admin-page-title");
  if (titleNode) {
    const page = ADMIN_PAGES.find((p) => p.id === activeId);
    titleNode.textContent = page?.label || "Admin";
  }

  const menuBtn = document.getElementById("admin-menu-btn");
  const drawer = document.getElementById("admin-drawer");
  const backdrop = document.getElementById("admin-drawer-backdrop");
  if (menuBtn && drawer && backdrop) {
    const open = () => drawer.classList.add("open");
    const close = () => drawer.classList.remove("open");
    menuBtn.addEventListener("click", open);
    backdrop.addEventListener("click", close);
    drawer.querySelectorAll("a").forEach((a) => a.addEventListener("click", close));
  }

  const drawerLinks = document.getElementById("admin-drawer-links");
  if (drawerLinks) {
    drawerLinks.innerHTML = ADMIN_PAGES.map((p) => `
      <a href="${p.href}" class="${p.id === activeId ? "active" : ""}">${p.label}</a>
    `).join("");
  }

  const logoutBtn = document.getElementById("admin-logout");
  if (logoutBtn) {
    logoutBtn.addEventListener("click", async () => {
      await signOut(auth);
      window.location.href = "user_auth.html";
    });
  }
};

export const mergeEntries = ({ fuelLogs, serviceLogs, otherCharges }, usersByUid = new Map()) => {
  const normalizedFuel = fuelLogs.map((row) => ({
    id: row.id,
    category: "fuel",
    uid: row.uid || "",
    user_name: row.user_name || userName(usersByUid.get(row.uid)),
    date_ms: rowTime(row),
    amount: Number(row.fuel_total_cost || 0),
    liters: Number(row.fuel_volume || 0),
    odometer: Number(row.odometer_reading || 0),
    mileage: Number.isFinite(Number(row.mileage_value)) ? Number(row.mileage_value) : null,
    notes: row.notes || "",
    source: row
  }));

  const normalizedService = serviceLogs.map((row) => ({
    id: row.id,
    category: "service",
    uid: row.uid || "",
    user_name: row.user_name || userName(usersByUid.get(row.uid)),
    date_ms: rowTime(row),
    amount: Number(row.amount || 0),
    liters: 0,
    odometer: Number(row.odometer || 0),
    mileage: null,
    notes: row.notes || "",
    source: row
  }));

  const normalizedOther = otherCharges.map((row) => ({
    id: row.id,
    category: "other",
    uid: row.uid || "",
    user_name: row.user_name || userName(usersByUid.get(row.uid)),
    date_ms: rowTime(row),
    amount: Number(row.amount || 0),
    liters: 0,
    odometer: 0,
    mileage: null,
    notes: row.notes || "",
    source: row
  }));

  return [...normalizedFuel, ...normalizedService, ...normalizedOther].sort((a, b) => b.date_ms - a.date_ms);
};
