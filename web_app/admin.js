import { initializeApp } from "https://www.gstatic.com/firebasejs/10.11.1/firebase-app.js";
import {
  getFirestore,
  collection,
  addDoc,
  deleteDoc,
  getDocs,
  doc,
  query,
  orderBy,
  serverTimestamp,
  setDoc,
  updateDoc
} from "https://www.gstatic.com/firebasejs/10.11.1/firebase-firestore.js";
import {
  getAuth,
  onAuthStateChanged,
  signOut,
  createUserWithEmailAndPassword
} from "https://www.gstatic.com/firebasejs/10.11.1/firebase-auth.js";

const firebaseConfig = {
  apiKey: "AIzaSyAcURt5oESeWiwGSeC7wURpiXU5EzoVrsU",
  authDomain: "fueltrackerapp-39888.firebaseapp.com",
  projectId: "fueltrackerapp-39888",
  storageBucket: "fueltrackerapp-39888.firebasestorage.app",
  messagingSenderId: "117648756158",
  appId: "1:117648756158:web:cfbbaafa805448b7843def"
};

const ADMIN_UID = "3ImkJFQsyAMEXPLE6Ipq8nQ0wVs1";

const app = initializeApp(firebaseConfig);
const auth = getAuth(app);
const db = getFirestore(app);

const secondaryApp = initializeApp(firebaseConfig, "secondary");
const secondaryAuth = getAuth(secondaryApp);

const logoutBtn = document.getElementById("logout");
const form = document.getElementById("user-form");
const clearBtn = document.getElementById("clear-form");
const refreshUsersBtn = document.getElementById("refresh-users");
const refreshLogsBtn = document.getElementById("refresh-logs");
const usersTable = document.querySelector("#users-table tbody");
const logsTable = document.querySelector("#logs-table tbody");
const statusBox = document.getElementById("status");

const statUsers = document.getElementById("stat-users");
const statLogs = document.getElementById("stat-logs");

const setStatus = (msg, isError = false) => {
  statusBox.textContent = msg;
  statusBox.style.display = "block";
  statusBox.style.background = isError ? "#fff2f2" : "#f1fff6";
  statusBox.style.borderColor = isError ? "#ffd6d6" : "#bfe9c9";
  statusBox.style.color = isError ? "#9a2d2d" : "#1b5e20";
};

const formatDate = (ts) => {
  if (!ts) return "—";
  try {
    return ts.toDate().toLocaleString();
  } catch {
    return "—";
  }
};

const renderUsers = (users) => {
  usersTable.innerHTML = "";
  users.forEach((u) => {
    const row = document.createElement("tr");
    const status = u.status || "active";
    row.innerHTML = `
      <td>${[u.first_name, u.last_name].filter(Boolean).join(" ") || "—"}</td>
      <td>${u.email || "—"}</td>
      <td>${status}</td>
      <td>${formatDate(u.createdAt)}</td>
      <td class="table-actions">
        <button type="button" data-id="${u.id}" data-action="toggle">${status === "restricted" ? "Unrestrict" : "Restrict"}</button>
        <button type="button" data-id="${u.id}" data-action="delete">Delete profile</button>
      </td>
    `;
    usersTable.appendChild(row);
  });
  statUsers.textContent = String(users.length);
};

const renderLogs = (logs) => {
  logsTable.innerHTML = "";
  logs.forEach((l) => {
    const row = document.createElement("tr");
    row.innerHTML = `
      <td>${l.user_name || l.user_email || "—"}</td>
      <td>${l.fuel_type || "—"}</td>
      <td>${l.fuel_volume ?? "—"}</td>
      <td>${l.fuel_total_cost ?? "—"}</td>
      <td>${formatDate(l.date)}</td>
      <td class="table-actions">
        <button type="button" data-id="${l.id}" data-action="delete-log">Delete</button>
      </td>
    `;
    logsTable.appendChild(row);
  });
  statLogs.textContent = String(logs.length);
};

const fetchUsers = async () => {
  const q = query(collection(db, "users"), orderBy("createdAt", "desc"));
  const snap = await getDocs(q);
  const users = [];
  snap.forEach((d) => users.push({ id: d.id, ...d.data() }));
  renderUsers(users);
};

const fetchLogs = async () => {
  const q = query(collection(db, "fuel_logs"), orderBy("date", "desc"));
  const snap = await getDocs(q);
  const logs = [];
  snap.forEach((d) => logs.push({ id: d.id, ...d.data() }));
  renderLogs(logs);
};

form.addEventListener("submit", async (e) => {
  e.preventDefault();
  const data = Object.fromEntries(new FormData(form).entries());
  try {
    const cred = await createUserWithEmailAndPassword(secondaryAuth, data.email, data.password);
    await setDoc(doc(db, "users", cred.user.uid), {
      first_name: data.first_name,
      last_name: data.last_name,
      email: data.email,
      status: "active",
      createdAt: serverTimestamp(),
      createdBy: auth.currentUser?.uid || ""
    });
    await signOut(secondaryAuth);
    setStatus(`User created: ${data.email}`);
    form.reset();
    await fetchUsers();
  } catch (err) {
    setStatus(err.message, true);
  }
});

clearBtn.addEventListener("click", () => form.reset());
refreshUsersBtn.addEventListener("click", () => fetchUsers());
refreshLogsBtn.addEventListener("click", () => fetchLogs());

usersTable.addEventListener("click", async (e) => {
  const id = e.target.getAttribute("data-id");
  const action = e.target.getAttribute("data-action");
  if (!id || !action) return;
  try {
    if (action === "toggle") {
      const rowStatus = e.target.textContent === "Restrict" ? "restricted" : "active";
      await updateDoc(doc(db, "users", id), { status: rowStatus, updatedAt: serverTimestamp() });
      setStatus(`User ${rowStatus}.`);
      await fetchUsers();
    }
    if (action === "delete") {
      await deleteDoc(doc(db, "users", id));
      setStatus("User profile deleted. Auth account remains.");
      await fetchUsers();
    }
  } catch (err) {
    setStatus(err.message, true);
  }
});

logsTable.addEventListener("click", async (e) => {
  const id = e.target.getAttribute("data-id");
  const action = e.target.getAttribute("data-action");
  if (action !== "delete-log") return;
  try {
    await deleteDoc(doc(db, "fuel_logs", id));
    setStatus("Log deleted.");
    await fetchLogs();
  } catch (err) {
    setStatus(err.message, true);
  }
});

logoutBtn.addEventListener("click", async () => {
  await signOut(auth);
  window.location.href = "user_auth.html";
});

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
  await fetchUsers();
  await fetchLogs();
});

setStatus("Ready.");
