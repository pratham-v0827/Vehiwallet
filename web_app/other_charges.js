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

const form = document.getElementById("other-form");
const list = document.getElementById("other-list");
let currentUser = null;
let previewMode = false;

const toMillis = (entry) => (entry?.date?.seconds ? entry.date.seconds * 1000 : 0);

async function loadCharges() {
  const q = query(collection(db, "other_charges"), where("uid", "==", currentUser.uid));
  const snap = await getDocs(q);
  const rows = snap.docs.map((d) => d.data()).sort((a, b) => toMillis(b) - toMillis(a));

  list.innerHTML = "";
  if (!rows.length) {
    list.innerHTML = `<div class="empty-state">No other charges yet.</div>`;
    return;
  }

  rows.forEach((item) => {
    const dt = item.date?.seconds ? new Date(item.date.seconds * 1000) : null;
    const el = document.createElement("div");
    el.className = "entry";
    el.innerHTML = `
      <h3>${escapeHtml(item.category_name || "Charge")}</h3>
      <div class="entry-grid">
        <span><strong>Date</strong> ${dt ? dt.toLocaleDateString() : "—"}</span>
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

  await addDoc(collection(db, "other_charges"), {
    uid: currentUser.uid,
    user_email: currentUser.email || "",
    category_name: data.category_name,
    amount: Number(data.amount),
    notes: data.notes || "",
    date: data.charge_date ? Timestamp.fromDate(new Date(`${data.charge_date}T00:00:00`)) : Timestamp.now(),
    createdAt: Timestamp.now()
  });

  form.reset();
  await loadCharges();
  showToast("Charge added.");
});

requireUser(async ({ user, profile }) => {
  currentUser = user;
  previewMode = isPreviewProfile(profile);
  await loadCharges();
});

