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

const statusPill = document.getElementById("account-status");
const emailLabel = document.getElementById("account-email");
const form = document.getElementById("profile-form");

const applyUiSettings = (profile) => {
  document.body.classList.toggle("fixed-topbar", profile?.ui_fixed_topbar !== false);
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
    statusPill.textContent = currentProfile.status || "active";
    applyUiSettings(currentProfile);
  } else {
    form.email.value = currentUser.email || "";
    await setDoc(profileRef, {
      email: currentUser.email,
      status: "active",
      createdAt: serverTimestamp()
    }, { merge: true });
    statusPill.textContent = "active";
    applyUiSettings(null);
  }
  emailLabel.textContent = currentUser.email || "";
};

form.addEventListener("submit", async (e) => {
  e.preventDefault();
  if (!currentUser) return;
  if (isPreviewAccount(currentProfile, currentUser)) {
    alert("Not available in preview mode. Please login/register.");
    return;
  }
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
});
