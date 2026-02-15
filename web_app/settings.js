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

const settingsForm = document.getElementById("settings-form");
const mileageMethodInput = document.getElementById("mileage_method");
const fuelGaugeField = document.getElementById("fuel-gauge-trigger-field");
const gaugeEnabledInput = document.getElementById("gauge_trigger_enabled");
const gaugeEnableWrap = document.getElementById("gauge-trigger-enable-wrap");
const fixedTopbarInput = document.getElementById("ui_fixed_topbar");
const fillupsDisplayLimitInput = document.getElementById("ui_fillups_display_limit");

const clampFillupsLimit = (value) => {
  const n = Number(value);
  if (!Number.isFinite(n)) return 20;
  if (n < 10) return 10;
  if (n > 50) return 50;
  return [10, 20, 30, 50].includes(n) ? n : 20;
};

const refreshSettingsUi = () => {
  const isGaugeMode = mileageMethodInput.value === "gauge";
  gaugeEnableWrap.style.display = isGaugeMode ? "inline-flex" : "none";
  fuelGaugeField.style.display = isGaugeMode && gaugeEnabledInput.checked ? "block" : "none";
};

const applyUiSettings = () => {
  document.body.classList.toggle("fixed-topbar", fixedTopbarInput.checked);
};

const loadSettings = async () => {
  const profileRef = doc(db, "users", currentUser.uid);
  const snap = await getDoc(profileRef);
  if (snap.exists()) {
    currentProfile = snap.data();
    if (currentProfile.status === "restricted") {
      await signOut(auth);
      window.location.href = "user_auth.html?restricted=1";
      return;
    }
    settingsForm.mileage_method.value = currentProfile.mileage_method || "full_tank";
    settingsForm.fuel_gauge_trigger.value = currentProfile.fuel_gauge_trigger || "1";
    settingsForm.gauge_trigger_enabled.checked = currentProfile.gauge_trigger_enabled !== false;
    settingsForm.ui_fixed_topbar.checked = currentProfile.ui_fixed_topbar !== false;
    settingsForm.ui_fillups_display_limit.value = String(clampFillupsLimit(currentProfile.ui_fillups_display_limit));
  } else {
    settingsForm.mileage_method.value = "full_tank";
    settingsForm.fuel_gauge_trigger.value = "1";
    settingsForm.gauge_trigger_enabled.checked = true;
    settingsForm.ui_fixed_topbar.checked = true;
    settingsForm.ui_fillups_display_limit.value = "20";
  }
  applyUiSettings();
  refreshSettingsUi();
};

mileageMethodInput.addEventListener("change", refreshSettingsUi);
gaugeEnabledInput.addEventListener("change", refreshSettingsUi);
fixedTopbarInput.addEventListener("change", applyUiSettings);

settingsForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  if (!currentUser) return;
  const data = Object.fromEntries(new FormData(settingsForm).entries());
  const fillupsLimit = clampFillupsLimit(data.ui_fillups_display_limit);
  await setDoc(doc(db, "users", currentUser.uid), {
    mileage_method: data.mileage_method || "full_tank",
    fuel_gauge_trigger: data.fuel_gauge_trigger || "1",
    gauge_trigger_enabled: data.gauge_trigger_enabled === "on",
    ui_fixed_topbar: data.ui_fixed_topbar === "on",
    ui_fillups_display_limit: fillupsLimit,
    updatedAt: serverTimestamp()
  }, { merge: true });
  currentProfile = {
    ...(currentProfile || {}),
    mileage_method: data.mileage_method || "full_tank",
    fuel_gauge_trigger: data.fuel_gauge_trigger || "1",
    gauge_trigger_enabled: data.gauge_trigger_enabled === "on",
    ui_fixed_topbar: data.ui_fixed_topbar === "on",
    ui_fillups_display_limit: fillupsLimit
  };
  applyUiSettings();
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
  await loadSettings();
});
