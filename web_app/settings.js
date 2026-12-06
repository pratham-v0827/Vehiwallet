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
  serverTimestamp,
  arrayUnion
} from "https://www.gstatic.com/firebasejs/10.11.1/firebase-firestore.js";

import { firebaseConfig, PREVIEW_EMAIL } from "./firebase_config.js";

// Same rule as session_utils.isPreviewProfile and firestore.rules (flag or the preview email).
const isPreviewAccount = (profile, user) =>
  profile?.preview_mode === true ||
  [profile?.email, user?.email].some((email) => String(email || "").toLowerCase() === String(PREVIEW_EMAIL).toLowerCase());

const app = initializeApp(firebaseConfig);
const auth = initializeAuth(app, {
  persistence: [indexedDBLocalPersistence, browserLocalPersistence, browserSessionPersistence]
});
const db = getFirestore(app);

let currentUser = null;
let currentProfile = null;
let previewMode = false;

const settingsForm = document.getElementById("settings-form");
const mileageMethodInput = document.getElementById("mileage_method");
const fuelGaugeField = document.getElementById("fuel-gauge-trigger-field");
const gaugeEnabledInput = document.getElementById("gauge_trigger_enabled");
const gaugeEnableWrap = document.getElementById("gauge-trigger-enable-wrap");
const fixedTopbarInput = document.getElementById("ui_fixed_topbar");
const fillupsDisplayLimitInput = document.getElementById("ui_fillups_display_limit");
const appReportForm = document.getElementById("app-report-form");

const showToast = (message, isError = false) => {
  if (!message) return;
  let toast = document.getElementById("vw-toast");
  if (!toast) {
    toast = document.createElement("div");
    toast.id = "vw-toast";
    toast.style.position = "fixed";
    toast.style.left = "50%";
    toast.style.bottom = "20px";
    toast.style.transform = "translateX(-50%)";
    toast.style.padding = "10px 14px";
    toast.style.borderRadius = "10px";
    toast.style.fontSize = "0.9rem";
    toast.style.zIndex = "99999";
    toast.style.maxWidth = "86vw";
    toast.style.textAlign = "center";
    document.body.appendChild(toast);
  }
  toast.textContent = message;
  toast.style.background = isError ? "rgba(146,44,44,0.95)" : "rgba(14,110,106,0.95)";
  toast.style.color = "#fff";
  toast.style.opacity = "1";
  clearTimeout(showToast._timer);
  showToast._timer = setTimeout(() => {
    toast.style.opacity = "0";
  }, 2400);
};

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
    previewMode = isPreviewAccount(currentProfile, currentUser);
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
  if (previewMode || isPreviewAccount(currentProfile, currentUser)) {
    showToast("Not available in preview mode. Please login/register.", true);
    return;
  }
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

appReportForm?.addEventListener("submit", async (e) => {
  e.preventDefault();
  if (!currentUser) return;
  if (previewMode) {
    showToast("Not available in preview mode. Please login/register.", true);
    return;
  }
  const data = Object.fromEntries(new FormData(appReportForm).entries());
  const type = String(data.report_type || "feedback");
  const message = String(data.report_message || "").trim();
  if (!message) {
    alert("Please enter report details.");
    return;
  }

  const reportPayload = {
    type,
    message,
    page: "settings.html",
    platform: window.Capacitor?.getPlatform?.() || "web",
    reportedAt: new Date().toISOString(),
    user_agent: navigator.userAgent || "",
    recent_logs: (() => {
      try {
        const logs = JSON.parse(localStorage.getItem("vehiwallet_client_logs") || "[]");
        return Array.isArray(logs) ? logs.slice(-12) : [];
      } catch {
        return [];
      }
    })()
  };

  const patch = {
    updatedAt: serverTimestamp()
  };

  if (type === "crash" || type === "bug") {
    patch.app_crash_reports = arrayUnion({
      ...reportPayload,
      severity: type === "crash" ? "critical" : "high"
    });
  } else {
    patch.app_feedback_reports = arrayUnion(reportPayload);
  }

  await setDoc(doc(db, "users", currentUser.uid), patch, { merge: true });
  appReportForm.reset();
  showToast("Report submitted successfully.");
});
