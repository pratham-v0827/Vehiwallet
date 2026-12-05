import { onAuthStateChanged, signOut } from "https://www.gstatic.com/firebasejs/10.11.1/firebase-auth.js";
import { arrayUnion, doc, getDoc, setDoc, serverTimestamp } from "https://www.gstatic.com/firebasejs/10.11.1/firebase-firestore.js";
import { auth, db, ADMIN_UID } from "./firebase_client.js";

import { PREVIEW_EMAIL } from "./firebase_config.js";
export { PREVIEW_EMAIL };
export const isPreviewProfile = (profile) => profile?.preview_mode === true || String(profile?.email || "").toLowerCase() === PREVIEW_EMAIL;

export const money = (value) =>
  new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", maximumFractionDigits: 2 }).format(value || 0);

export function showToast(message, isError = false) {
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
}

function applyUiSettings(profile) {
  const fixedTopbarEnabled = profile?.ui_fixed_topbar !== false;
  document.body.classList.toggle("fixed-topbar", fixedTopbarEnabled);
  document.body.classList.toggle("preview-mode", isPreviewProfile(profile));
}

export function bindShellMenu() {
  const drawer = document.querySelector(".drawer");
  const menuBtn = document.querySelector(".menu-btn");
  const backdrop = document.querySelector(".drawer-backdrop");
  if (drawer && menuBtn && backdrop) {
    menuBtn.addEventListener("click", () => drawer.classList.add("active"));
    backdrop.addEventListener("click", () => drawer.classList.remove("active"));
  }

  const userMenuBtn = document.getElementById("user-menu-btn");
  const userMenu = document.getElementById("user-menu");
  if (userMenuBtn && userMenu) {
    userMenuBtn.addEventListener("click", () => userMenu.classList.toggle("active"));
    document.addEventListener("click", (e) => {
      if (!userMenu.contains(e.target) && !userMenuBtn.contains(e.target)) {
        userMenu.classList.remove("active");
      }
    });
  }
}

export function bindProfileAndLogout() {
  const editBtn = document.getElementById("edit-profile");
  const settingsBtn = document.getElementById("open-settings");
  const logoutBtn = document.getElementById("logout");
  const userMenu = document.getElementById("user-menu");

  if (userMenu && !document.getElementById("report-issue")) {
    const reportBtn = document.createElement("button");
    reportBtn.type = "button";
    reportBtn.id = "report-issue";
    reportBtn.textContent = "Report issue";
    reportBtn.addEventListener("click", () => {
      window.location.href = "settings.html#app-reports";
    });
    userMenu.appendChild(reportBtn);
  }

  if (editBtn) {
    editBtn.addEventListener("click", () => {
      window.location.href = "profile.html";
    });
  }

  if (settingsBtn) {
    settingsBtn.addEventListener("click", () => {
      window.location.href = "settings.html";
    });
  }

  if (logoutBtn) {
    logoutBtn.addEventListener("click", async () => {
      await signOut(auth);
      window.location.href = "user_auth.html";
    });
  }
}

async function trackAppTelemetry(user, profile) {
  const isNative = Boolean(window.Capacitor?.isNativePlatform?.());
  if (!user?.uid) return;

  const installStorageKey = "vehiwallet_app_install_id";
  const syncStorageKey = "vehiwallet_app_telemetry_sync_date";
  const promptKey = "vehiwallet_location_prompted";

  let installId = localStorage.getItem(installStorageKey);
  if (isNative && !installId) {
    installId = `${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
    localStorage.setItem(installStorageKey, installId);
  }

  const today = new Date().toISOString().slice(0, 10);
  const alreadySyncedToday = localStorage.getItem(syncStorageKey) === today;

  const deviceSummary = (() => {
    const platform = window.Capacitor?.getPlatform?.() || "web";
    const ua = navigator.userAgent || "";
    return `${platform} | ${ua.slice(0, 140)}`;
  })();

  const shouldPromptLocation = isNative && localStorage.getItem(promptKey) !== "1";
  let locationPayload = null;

  if (shouldPromptLocation && navigator.geolocation) {
    try {
      locationPayload = await new Promise((resolve, reject) => {
        navigator.geolocation.getCurrentPosition(
          (pos) => resolve({
            lat: Number(pos.coords.latitude.toFixed(5)),
            lon: Number(pos.coords.longitude.toFixed(5))
          }),
          (err) => reject(err),
          { enableHighAccuracy: true, timeout: 14000, maximumAge: 0 }
        );
      });
    } catch {
      // no-op
    } finally {
      localStorage.setItem(promptKey, "1");
    }
  }

  if (alreadySyncedToday && !locationPayload) return;

  const source = isNative ? "app" : "web";
  const patch = {
    app_platform: window.Capacitor?.getPlatform?.() || "web",
    app_user_agent: navigator.userAgent || "",
    app_device_summary: deviceSummary,
    app_last_active_at: serverTimestamp(),
    app_last_session_source: source,
    app_last_active_source: source,
    updatedAt: serverTimestamp()
  };
  if (source === "app") {
    patch.app_last_active_app_at = serverTimestamp();
  } else {
    patch.app_last_active_web_at = serverTimestamp();
  }
  if (isNative && installId) {
    patch.app_install_id = installId;
  }

  if (locationPayload) {
    patch.app_last_location = locationPayload;
    patch.app_last_location_label = `Lat ${locationPayload.lat}, Lon ${locationPayload.lon}`;
  } else if (profile?.app_last_location_label) {
    patch.app_last_location_label = profile.app_last_location_label;
  }

  await setDoc(doc(db, "users", user.uid), patch, { merge: true });

  try {
    const pending = JSON.parse(localStorage.getItem("vehiwallet_pending_crash_reports") || "[]");
    if (Array.isArray(pending) && pending.length) {
      await setDoc(doc(db, "users", user.uid), {
        app_crash_reports: arrayUnion(...pending)
      }, { merge: true });
      localStorage.removeItem("vehiwallet_pending_crash_reports");
    }
  } catch {
    // ignore malformed queue
  }

  localStorage.setItem(syncStorageKey, today);
}

export function requireUser(onReady) {
  onAuthStateChanged(auth, async (user) => {
    if (!user) {
      window.location.href = "user_auth.html";
      return;
    }

    if (user.uid === ADMIN_UID) {
      window.location.href = "admin.html";
      return;
    }

    try {
      const snap = await getDoc(doc(db, "users", user.uid));
      const profile = snap.exists() ? snap.data() : null;

      if (profile?.status === "restricted") {
        await signOut(auth);
        window.location.href = "user_auth.html?restricted=1";
        return;
      }

      const displayName = `${profile?.first_name || ""} ${profile?.last_name || ""}`.trim() || user.email || "User";
      const userName = document.getElementById("user-name");
      if (userName) userName.textContent = displayName;
      applyUiSettings(profile);
      await trackAppTelemetry(user, profile);

      onReady({ user, profile });
    } catch {
      applyUiSettings(null);
      await trackAppTelemetry(user, null);
      onReady({ user, profile: null });
    }
  });
}
