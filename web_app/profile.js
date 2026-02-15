import { initializeApp } from "https://www.gstatic.com/firebasejs/10.11.1/firebase-app.js";
import {
  initializeAuth,
  onAuthStateChanged,
  signOut,
  indexedDBLocalPersistence,
  browserLocalPersistence,
  browserSessionPersistence
} from "https://www.gstatic.com/firebasejs/10.11.1/firebase-auth.js";
import {
  getFirestore,
  doc,
  getDoc,
  setDoc,
  serverTimestamp
} from "https://www.gstatic.com/firebasejs/10.11.1/firebase-firestore.js";

const firebaseConfig = {
  apiKey: "AIzaSyAcURt5oESeWiwGSeC7wURpiXU5EzoVrsU",
  authDomain: "fueltrackerapp-39888.firebaseapp.com",
  projectId: "fueltrackerapp-39888",
  storageBucket: "fueltrackerapp-39888.firebasestorage.app",
  messagingSenderId: "117648756158",
  appId: "1:117648756158:web:cfbbaafa805448b7843def"
};

const app = initializeApp(firebaseConfig);
const auth = initializeAuth(app, {
  persistence: [indexedDBLocalPersistence, browserLocalPersistence, browserSessionPersistence]
});
const db = getFirestore(app);

let currentUser = null;
let currentProfile = null;

const statusPill = document.getElementById("account-status");
const emailLabel = document.getElementById("account-email");
const form = document.getElementById("profile-form");
const settingsForm = document.getElementById("settings-form");
const mileageMethodInput = document.getElementById("mileage_method");
const fuelGaugeField = document.getElementById("fuel-gauge-trigger-field");
const gaugeEnabledInput = document.getElementById("gauge_trigger_enabled");
const gaugeEnableWrap = document.getElementById("gauge-trigger-enable-wrap");

const refreshSettingsUi = () => {
  const isGaugeMode = mileageMethodInput.value === "gauge";
  gaugeEnableWrap.style.display = isGaugeMode ? "inline-flex" : "none";
  fuelGaugeField.style.display = isGaugeMode && gaugeEnabledInput.checked ? "block" : "none";
};

const loadProfile = async () => {
  const profileRef = doc(db, "users", currentUser.uid);
  const snap = await getDoc(profileRef);
  if (snap.exists()) {
    currentProfile = snap.data();
    if (currentProfile.status === "restricted") {
      await signOut(auth);
      window.location.href = "user_auth.html?restricted=1";
      return;
    }
    form.first_name.value = currentProfile.first_name || "";
    form.last_name.value = currentProfile.last_name || "";
    form.email.value = currentProfile.email || currentUser.email || "";
    form.gender.value = currentProfile.gender || "";
    form.vehicle_type.value = currentProfile.vehicle_type || "";
    form.vehicle_model.value = currentProfile.vehicle_model || "";
    form.fuel_type.value = currentProfile.fuel_type || "";
    form.registration_number.value = currentProfile.registration_number || "";
    settingsForm.mileage_method.value = currentProfile.mileage_method || "full_tank";
    settingsForm.fuel_gauge_trigger.value = currentProfile.fuel_gauge_trigger || "1";
    settingsForm.gauge_trigger_enabled.checked = currentProfile.gauge_trigger_enabled !== false;
    refreshSettingsUi();
    statusPill.textContent = currentProfile.status || "active";
  } else {
    form.email.value = currentUser.email || "";
    await setDoc(profileRef, {
      email: currentUser.email,
      status: "active",
      createdAt: serverTimestamp()
    });
    statusPill.textContent = "active";
    settingsForm.mileage_method.value = "full_tank";
    settingsForm.fuel_gauge_trigger.value = "1";
    settingsForm.gauge_trigger_enabled.checked = true;
    refreshSettingsUi();
  }
  emailLabel.textContent = currentUser.email || "";
};

form.addEventListener("submit", async (e) => {
  e.preventDefault();
  if (!currentUser) return;
  const data = Object.fromEntries(new FormData(form).entries());
  await setDoc(doc(db, "users", currentUser.uid), {
    ...currentProfile,
    ...data,
    email: currentUser.email,
    updatedAt: serverTimestamp(),
    status: currentProfile?.status || "active"
  }, { merge: true });
  alert("Profile updated.");
});

mileageMethodInput.addEventListener("change", refreshSettingsUi);
gaugeEnabledInput.addEventListener("change", refreshSettingsUi);

settingsForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  if (!currentUser) return;
  const data = Object.fromEntries(new FormData(settingsForm).entries());
  await setDoc(doc(db, "users", currentUser.uid), {
    mileage_method: data.mileage_method || "full_tank",
    fuel_gauge_trigger: data.fuel_gauge_trigger || "1",
    gauge_trigger_enabled: data.gauge_trigger_enabled === "on",
    updatedAt: serverTimestamp()
  }, { merge: true });
  alert("Settings updated.");
});

const logoutBtn = document.getElementById("logout");
logoutBtn.addEventListener("click", async () => {
  await signOut(auth);
  window.location.href = "user_auth.html";
});

onAuthStateChanged(auth, async (user) => {
  if (!user) {
    window.location.href = "user_auth.html";
    return;
  }
  currentUser = user;
  await loadProfile();
  if (window.location.hash === "#settings") {
    document.getElementById("settings")?.scrollIntoView({ behavior: "smooth", block: "start" });
  }
});
