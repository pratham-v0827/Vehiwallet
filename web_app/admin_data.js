import {
  bindAdminLayout,
  createStatus,
  db,
  deleteDoc,
  doc,
  downloadCsv,
  ensureAdmin,
  fetchAdminDataset,
  inRange,
  mergeEntries,
  parseDateInputToRange,
  serverTimestamp,
  updateDoc,
  userName
} from "./admin_common.js";
import { escapeHtml } from "./html_utils.js";

bindAdminLayout("data");
const status = createStatus("data-status");

const userEl = document.getElementById("data-user");
const categoryEl = document.getElementById("data-category");
const fromEl = document.getElementById("data-from");
const toEl = document.getElementById("data-to");
const tableBody = document.querySelector("#data-table tbody");
const countNote = document.getElementById("data-count-note");
const selectAll = document.getElementById("select-all");

let dataset = { users: [], fuelLogs: [], serviceLogs: [], otherCharges: [] };
let allEntries = [];
let filteredEntries = [];

const collectionNameByCategory = {
  fuel: "fuel_logs",
  service: "service_logs",
  other: "other_charges"
};

const getSelectedIds = () =>
  [...tableBody.querySelectorAll("input.row-select:checked")].map((n) => ({
    id: n.dataset.id,
    category: n.dataset.category
  }));

const render = () => {
  const { from, to } = parseDateInputToRange(fromEl.value, toEl.value);
  const selectedUser = userEl.value;
  const selectedCategory = categoryEl.value;

  filteredEntries = allEntries.filter((entry) => {
    if (selectedUser !== "all" && entry.uid !== selectedUser) return false;
    if (selectedCategory !== "all" && entry.category !== selectedCategory) return false;
    return inRange(entry.date_ms, from, to);
  });

  tableBody.innerHTML = "";
  filteredEntries.forEach((entry) => {
    const tr = document.createElement("tr");
    tr.innerHTML = `
      <td><input type="checkbox" class="row-select" data-id="${escapeHtml(entry.id)}" data-category="${escapeHtml(entry.category)}" /></td>
      <td>${escapeHtml(entry.category)}</td>
      <td>${escapeHtml(entry.user_name || "—")}</td>
      <td>${entry.date_ms ? escapeHtml(new Date(entry.date_ms).toLocaleString()) : "—"}</td>
      <td>${Number(entry.amount || 0).toFixed(2)}</td>
      <td>${escapeHtml(entry.odometer || "—")}</td>
      <td>${escapeHtml(entry.liters || "—")}</td>
      <td>${entry.mileage == null ? "NA" : Number(entry.mileage).toFixed(2)}</td>
      <td>${escapeHtml(entry.notes || "—")}</td>
    `;
    tableBody.appendChild(tr);
  });

  countNote.textContent = `${filteredEntries.length} records loaded.`;
};

const load = async () => {
  status.ok("Loading data management view...");
  dataset = await fetchAdminDataset();
  const usersByUid = new Map(dataset.users.map((u) => [u.id, u]));
  allEntries = mergeEntries(dataset, usersByUid);

  userEl.innerHTML = `<option value="all">All users</option>${dataset.users
    .sort((a, b) => userName(a).localeCompare(userName(b)))
    .map((u) => `<option value="${escapeHtml(u.id)}">${escapeHtml(userName(u))} (${escapeHtml(u.email || "")})</option>`)
    .join("")}`;

  render();
  status.ok("Data loaded.");
};

const exportRows = () => {
  const rows = filteredEntries.map((entry) => ({
    category: entry.category,
    uid: entry.uid,
    user_name: entry.user_name,
    date: entry.date_ms ? new Date(entry.date_ms).toISOString() : "",
    amount: Number(entry.amount || 0).toFixed(2),
    odometer: entry.odometer || "",
    liters: Number(entry.liters || 0).toFixed(2),
    mileage: entry.mileage == null ? "" : Number(entry.mileage).toFixed(3),
    notes: entry.notes || ""
  }));

  downloadCsv("admin_data_filtered.csv", rows, [
    { key: "category", label: "Category" },
    { key: "uid", label: "UID" },
    { key: "user_name", label: "User" },
    { key: "date", label: "Date" },
    { key: "amount", label: "Amount INR" },
    { key: "odometer", label: "Odometer" },
    { key: "liters", label: "Liters" },
    { key: "mileage", label: "Mileage" },
    { key: "notes", label: "Notes" }
  ]);
  status.ok("Filtered dataset CSV exported.");
};

const bulkArchive = async () => {
  const selected = getSelectedIds();
  if (!selected.length) {
    status.error("Select at least one record to archive.");
    return;
  }

  const ok = window.confirm(`Archive ${selected.length} selected records?`);
  if (!ok) return;

  for (const row of selected) {
    await updateDoc(doc(db, collectionNameByCategory[row.category], row.id), {
      archived: true,
      archivedAt: serverTimestamp(),
      archivedBy: "admin"
    });
  }

  await load();
  status.ok(`${selected.length} records archived.`);
};

const bulkDelete = async () => {
  const selected = getSelectedIds();
  if (!selected.length) {
    status.error("Select at least one record to delete.");
    return;
  }

  const safeCap = 200;
  if (selected.length > safeCap) {
    status.error(`Bulk delete safeguard: maximum ${safeCap} records at once.`);
    return;
  }

  const ok = window.confirm(`Delete ${selected.length} selected records permanently?`);
  if (!ok) return;

  for (const row of selected) {
    await deleteDoc(doc(db, collectionNameByCategory[row.category], row.id));
  }

  await load();
  status.ok(`${selected.length} records deleted.`);
};

document.getElementById("data-apply").addEventListener("click", () => {
  render();
  status.ok("Filters applied.");
});

[userEl, categoryEl, fromEl, toEl].forEach((el) => {
  el.addEventListener("input", render);
  el.addEventListener("change", render);
});

document.getElementById("data-export").addEventListener("click", exportRows);
document.getElementById("data-archive").addEventListener("click", () => bulkArchive().catch((err) => status.error(err.message || String(err))));
document.getElementById("data-delete").addEventListener("click", () => bulkDelete().catch((err) => status.error(err.message || String(err))));

selectAll.addEventListener("change", () => {
  tableBody.querySelectorAll("input.row-select").forEach((box) => {
    box.checked = selectAll.checked;
  });
});

ensureAdmin(async () => {
  try {
    await load();
  } catch (err) {
    console.error(err);
    status.error(`Failed to load data management: ${err.message || err}`);
  }
});
