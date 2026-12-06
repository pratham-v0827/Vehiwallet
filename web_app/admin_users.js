import { getApps, initializeApp } from "https://www.gstatic.com/firebasejs/10.11.1/firebase-app.js";
import { createUserWithEmailAndPassword, getAuth, signOut as authSignOut } from "https://www.gstatic.com/firebasejs/10.11.1/firebase-auth.js";
import {
  bindAdminLayout,
  createStatus,
  deleteDoc,
  doc,
  downloadCsv,
  ensureAdmin,
  fetchAdminDataset,
  formatDateTime,
  inRange,
  money,
  parseDateInputToRange,
  rowTime,
  serverTimestamp,
  setDoc,
  updateDoc,
  userName
} from "./admin_common.js";
import { escapeHtml } from "./html_utils.js";
import { auth, db } from "./admin_common.js";
import { firebaseConfig } from "./firebase_client.js";

bindAdminLayout("users");
const status = createStatus("users-status");

const form = document.getElementById("create-user-form");
const createClear = document.getElementById("create-clear");
const usersTableBody = document.querySelector("#users-table tbody");
const detailsBox = document.getElementById("selected-user-details");

const searchEl = document.getElementById("filter-search");
const statusEl = document.getElementById("filter-status");
const fromEl = document.getElementById("filter-from");
const toEl = document.getElementById("filter-to");

let users = [];
let logs = { fuelLogs: [], serviceLogs: [], otherCharges: [] };
let filteredUsers = [];

const secondaryApp = getApps().find((a) => a.name === "secondary-admin-create")
  || initializeApp(firebaseConfig, "secondary-admin-create");
const secondaryAuth = getAuth(secondaryApp);

const userActivity = (uid, fromMs = 0, toMs = Number.MAX_SAFE_INTEGER) => {
  const fuel = logs.fuelLogs.filter((x) => x.uid === uid && inRange(rowTime(x), fromMs, toMs));
  const service = logs.serviceLogs.filter((x) => x.uid === uid && inRange(rowTime(x), fromMs, toMs));
  const other = logs.otherCharges.filter((x) => x.uid === uid && inRange(rowTime(x), fromMs, toMs));

  const spend = fuel.reduce((s, x) => s + Number(x.fuel_total_cost || 0), 0)
    + service.reduce((s, x) => s + Number(x.amount || 0), 0)
    + other.reduce((s, x) => s + Number(x.amount || 0), 0);

  const last = [
    ...fuel.map((x) => rowTime(x)),
    ...service.map((x) => rowTime(x)),
    ...other.map((x) => rowTime(x))
  ].filter(Boolean).sort((a, b) => b - a)[0] || 0;

  return {
    fuel: fuel.length,
    service: service.length,
    other: other.length,
    spend,
    total: fuel.length + service.length + other.length,
    last
  };
};

const renderDetails = (user) => {
  if (!user) {
    detailsBox.innerHTML = "No user selected.";
    return;
  }
  const { from, to } = parseDateInputToRange(fromEl.value, toEl.value);
  const activity = userActivity(user.id, from, to);

  detailsBox.innerHTML = `
    <div><strong>${escapeHtml(userName(user))}</strong></div>
    <div>Email: ${escapeHtml(user.email || "—")}</div>
    <div>Status: ${escapeHtml(String(user.status || "active").toUpperCase())}</div>
    <div>Created: ${escapeHtml(formatDateTime(user.createdAt))}</div>
    <hr style="border:none;border-top:1px solid #e8ecef;margin:10px 0;"/>
    <div><strong>User Activity (Selected Range)</strong></div>
    <div>Total entries: ${activity.total}</div>
    <div>Fuel/Service/Other: ${activity.fuel}/${activity.service}/${activity.other}</div>
    <div>Total spend: ${money(activity.spend)}</div>
    <div>Last activity: ${activity.last ? escapeHtml(new Date(activity.last).toLocaleString()) : "—"}</div>
  `;
};

const applyFilters = () => {
  const text = searchEl.value.trim().toLowerCase();
  const state = statusEl.value;
  const { from, to } = parseDateInputToRange(fromEl.value, toEl.value);

  filteredUsers = users.filter((u) => {
    const name = userName(u).toLowerCase();
    const email = String(u.email || "").toLowerCase();
    const created = rowTime(u);

    if (text && !name.includes(text) && !email.includes(text)) return false;
    if (state !== "all" && (u.status || "active") !== state) return false;
    if (fromEl.value || toEl.value) {
      if (!created || !inRange(created, from, to)) return false;
    }
    return true;
  }).sort((a, b) => rowTime(b) - rowTime(a));

  usersTableBody.innerHTML = "";
  filteredUsers.forEach((u) => {
    const row = document.createElement("tr");
    const st = u.status || "active";
    row.innerHTML = `
      <td>${escapeHtml(userName(u))}</td>
      <td>${escapeHtml(u.email || "—")}</td>
      <td><span class="admin-pill ${escapeHtml(st)}">${escapeHtml(st)}</span></td>
      <td>${escapeHtml(formatDateTime(u.createdAt))}</td>
      <td>
        <button class="admin-btn" data-action="view" data-id="${escapeHtml(u.id)}" type="button">View profile</button>
        <button class="admin-btn" data-action="activity" data-id="${escapeHtml(u.id)}" type="button">View activity</button>
        <button class="admin-btn" data-action="toggle" data-id="${escapeHtml(u.id)}" type="button">${st === "restricted" ? "Enable" : "Disable"}</button>
        <button class="admin-btn danger" data-action="delete" data-id="${escapeHtml(u.id)}" type="button">Delete profile</button>
      </td>
    `;
    usersTableBody.appendChild(row);
  });
};

const reload = async () => {
  status.ok("Refreshing users...");
  const data = await fetchAdminDataset();
  users = data.users;
  logs = {
    fuelLogs: data.fuelLogs,
    serviceLogs: data.serviceLogs,
    otherCharges: data.otherCharges
  };
  applyFilters();
  status.ok(`Loaded ${filteredUsers.length} users.`);
};

form.addEventListener("submit", async (e) => {
  e.preventDefault();
  const payload = Object.fromEntries(new FormData(form).entries());
  try {
    status.ok("Creating user...");
    const cred = await createUserWithEmailAndPassword(secondaryAuth, payload.email, payload.password);
    await setDoc(doc(db, "users", cred.user.uid), {
      uid: cred.user.uid,
      email: payload.email,
      first_name: payload.first_name,
      last_name: payload.last_name,
      status: "active",
      createdAt: serverTimestamp(),
      createdBy: auth.currentUser?.uid || "",
      updatedAt: serverTimestamp()
    }, { merge: true });
    await authSignOut(secondaryAuth);
    form.reset();
    await reload();
    status.ok(`User created: ${payload.email}`);
  } catch (err) {
    console.error(err);
    status.error(`Failed to create user: ${err.message || err}`);
  }
});

createClear.addEventListener("click", () => form.reset());
document.getElementById("refresh-users").addEventListener("click", reload);

[searchEl, statusEl, fromEl, toEl].forEach((el) => el.addEventListener("input", applyFilters));
[statusEl, fromEl, toEl].forEach((el) => el.addEventListener("change", applyFilters));

document.getElementById("export-users").addEventListener("click", () => {
  const rows = filteredUsers.map((u) => {
    const activity = userActivity(u.id);
    return {
      name: userName(u),
      email: u.email || "",
      status: u.status || "active",
      created_at: formatDateTime(u.createdAt),
      total_entries: activity.total,
      total_spend: activity.spend.toFixed(2),
      last_activity: activity.last ? new Date(activity.last).toISOString() : ""
    };
  });

  downloadCsv("admin_users_filtered.csv", rows, [
    { key: "name", label: "Name" },
    { key: "email", label: "Email" },
    { key: "status", label: "Status" },
    { key: "created_at", label: "Created At" },
    { key: "total_entries", label: "Total Entries" },
    { key: "total_spend", label: "Total Spend INR" },
    { key: "last_activity", label: "Last Activity" }
  ]);
  status.ok("Filtered user CSV exported.");
});

usersTableBody.addEventListener("click", async (e) => {
  const btn = e.target.closest("button[data-action]");
  if (!btn) return;

  const action = btn.dataset.action;
  const id = btn.dataset.id;
  const user = users.find((u) => u.id === id);
  if (!user) return;

  try {
    if (action === "view" || action === "activity") {
      renderDetails(user);
      return;
    }

    if (action === "toggle") {
      const nextStatus = (user.status || "active") === "restricted" ? "active" : "restricted";
      await updateDoc(doc(db, "users", id), { status: nextStatus, updatedAt: serverTimestamp() });
      await reload();
      renderDetails(users.find((u) => u.id === id));
      status.ok(`User ${user.email} is now ${nextStatus}.`);
      return;
    }

    if (action === "delete") {
      const ok = window.confirm(`Delete profile for ${user.email}? Auth account remains unchanged.`);
      if (!ok) return;
      await deleteDoc(doc(db, "users", id));
      await reload();
      renderDetails(null);
      status.ok(`Profile deleted for ${user.email}.`);
    }
  } catch (err) {
    console.error(err);
    status.error(`Action failed: ${err.message || err}`);
  }
});

ensureAdmin(async () => {
  try {
    await reload();
  } catch (err) {
    console.error(err);
    status.error(`Unable to load user management: ${err.message || err}`);
  }
});
