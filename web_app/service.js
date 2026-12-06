import {
  addDoc,
  collection,
  getDocs,
  query,
  Timestamp,
  where
} from "https://www.gstatic.com/firebasejs/10.11.1/firebase-firestore.js";
import { db } from "./firebase_client.js";
import { bindProfileAndLogout, bindShellMenu, isPreviewProfile, money, requireUser, showToast } from "./session_utils.js";
import { escapeHtml } from "./html_utils.js";

bindShellMenu();
bindProfileAndLogout();

const form = document.getElementById("service-form");
const list = document.getElementById("service-list");
let currentUser = null;
let previewMode = false;

const toMillis = (entry) => (entry?.date?.seconds ? entry.date.seconds * 1000 : 0);

async function loadServices() {
  const q = query(collection(db, "service_logs"), where("uid", "==", currentUser.uid));
  const snap = await getDocs(q);
  const rows = snap.docs.map((d) => d.data()).sort((a, b) => toMillis(b) - toMillis(a));

  list.innerHTML = "";
  if (!rows.length) {
    list.innerHTML = `<div class="empty-state">No service entries yet.</div>`;
    return;
  }

  rows.forEach((item) => {
    const dt = item.date?.seconds ? new Date(item.date.seconds * 1000) : null;
    const el = document.createElement("div");
    el.className = "entry";
    el.innerHTML = `
      <h3>${escapeHtml(item.station_name || "Service")}</h3>
      <div class="entry-grid">
        <span><strong>Date</strong> ${dt ? dt.toLocaleDateString() : "—"}</span>
        <span><strong>Odometer</strong> ${escapeHtml(item.odometer ?? "—")} km</span>
        <span><strong>Amount</strong> ${money(item.amount)}</span>
        <span><strong>Notes</strong> ${escapeHtml(item.notes || "—")}</span>
      </div>
    `;
    list.appendChild(el);
  });
}

form.addEventListener("submit", async (e) => {
  e.preventDefault();
  if (previewMode) {
    showToast("Not available in preview mode. Please login/register.", true);
    return;
  }
  const data = Object.fromEntries(new FormData(form).entries());

  await addDoc(collection(db, "service_logs"), {
    uid: currentUser.uid,
    user_email: currentUser.email || "",
    station_name: data.station_name,
    odometer: Number(data.odometer),
    amount: Number(data.amount),
    notes: data.notes || "",
    date: data.service_date ? Timestamp.fromDate(new Date(`${data.service_date}T00:00:00`)) : Timestamp.now(),
    createdAt: Timestamp.now()
  });

  form.reset();
  await loadServices();
  showToast("Service entry added.");
});

requireUser(async ({ user, profile }) => {
  currentUser = user;
  previewMode = isPreviewProfile(profile);
  await loadServices();
});

