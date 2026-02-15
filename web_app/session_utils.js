import { onAuthStateChanged, signOut } from "https://www.gstatic.com/firebasejs/10.11.1/firebase-auth.js";
import { doc, getDoc } from "https://www.gstatic.com/firebasejs/10.11.1/firebase-firestore.js";
import { auth, db, ADMIN_UID } from "./firebase_client.js";

export const money = (value) =>
  new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", maximumFractionDigits: 2 }).format(value || 0);

function applyUiSettings(profile) {
  const fixedTopbarEnabled = profile?.ui_fixed_topbar !== false;
  document.body.classList.toggle("fixed-topbar", fixedTopbarEnabled);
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

      onReady({ user, profile });
    } catch {
      applyUiSettings(null);
      onReady({ user, profile: null });
    }
  });
}



