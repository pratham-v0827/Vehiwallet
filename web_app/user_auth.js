import { initializeApp } from "https://www.gstatic.com/firebasejs/10.11.1/firebase-app.js";
import {
  initializeAuth,
  onAuthStateChanged,
  createUserWithEmailAndPassword,
  signInWithEmailAndPassword,
  signOut,
  setPersistence,
  indexedDBLocalPersistence,
  browserLocalPersistence,
  browserSessionPersistence,
  sendPasswordResetEmail
} from "https://www.gstatic.com/firebasejs/10.11.1/firebase-auth.js";
import {
  getFirestore,
  doc,
  setDoc,
  getDoc,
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

const ADMIN_UID = "3ImkJFQsyAMEXPLE6Ipq8nQ0wVs1";

const app = initializeApp(firebaseConfig);
const auth = initializeAuth(app, {
  persistence: [indexedDBLocalPersistence, browserLocalPersistence, browserSessionPersistence]
});
const db = getFirestore();

const tabs = document.getElementById("auth-tabs");
const loginForm = document.getElementById("login-form");
const registerForm = document.getElementById("register-form");
const resetForm = document.getElementById("reset-form");
const alertBox = document.getElementById("auth-alert");
const remember = document.getElementById("remember");
const forgotLink = document.getElementById("forgot-link");
const resetBack = document.getElementById("reset-back");
const authTitle = document.getElementById("auth-title");
const authSubtitle = document.getElementById("auth-subtitle");
const launchScreen = document.getElementById("launch-screen");
const REMEMBER_KEY = "vehiwallet_remember";
const isNativeApp = Boolean(window.Capacitor?.isNativePlatform?.());

const setAlert = (show, msg, isError = true) => {
  alertBox.textContent = msg;
  alertBox.style.display = show ? "block" : "none";
  alertBox.style.background = isError ? "#fff2f2" : "#f1fff6";
  alertBox.style.borderColor = isError ? "#ffd6d6" : "#bfe9c9";
  alertBox.style.color = isError ? "#9a2d2d" : "#1b5e20";
};

const switchTab = (tab) => {
  const buttons = tabs.querySelectorAll(".tab-btn");
  buttons.forEach(btn => btn.classList.toggle("active", btn.dataset.tab === tab));
  loginForm.style.display = tab === "login" ? "block" : "none";
  registerForm.style.display = tab === "register" ? "block" : "none";
  resetForm.style.display = "none";
  tabs.style.display = "inline-flex";
  if (tab === "login") {
    authTitle.textContent = "Welcome back";
    authSubtitle.textContent = "Sign in to access your personal dashboard and fuel history.";
  } else {
    authTitle.textContent = "Join Vehiwallet";
    authSubtitle.textContent = "Create your account and start tracking every vehicle expense smarter.";
  }
  setAlert(false, "");
};

const showReset = () => {
  loginForm.style.display = "none";
  registerForm.style.display = "none";
  resetForm.style.display = "block";
  tabs.style.display = "none";
  authTitle.textContent = "Reset password";
  authSubtitle.textContent = "Enter your email and we will send a secure reset link.";
  setAlert(false, "");
};

tabs.addEventListener("click", (e) => {
  if (e.target.matches(".tab-btn")) {
    switchTab(e.target.dataset.tab);
  }
});

forgotLink.addEventListener("click", () => showReset());
resetBack.addEventListener("click", () => switchTab("login"));

loginForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  const data = Object.fromEntries(new FormData(loginForm).entries());
  try {
    const useLocal = remember.checked;
    localStorage.setItem(REMEMBER_KEY, useLocal ? "1" : "0");
    await setPersistence(auth, useLocal ? browserLocalPersistence : browserSessionPersistence);
    const cred = await signInWithEmailAndPassword(auth, data.email, data.password);
    if (cred.user.uid === ADMIN_UID) {
      window.location.href = "admin.html";
      return;
    }
    const snap = await getDoc(doc(db, "users", cred.user.uid));
    if (snap.exists() && snap.data().status === "restricted") {
      await signOut(auth);
      setAlert(true, "Admin has restricted your access. Please contact site admin.");
      return;
    }
    window.location.href = "web_page.html";
  } catch (err) {
    setAlert(true, err.message);
  }
});

resetForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  const data = Object.fromEntries(new FormData(resetForm).entries());
  try {
    await sendPasswordResetEmail(auth, data.email);
    setAlert(true, "Reset link sent to your email. Check your inbox.", false);
  } catch (err) {
    if (err?.code === "auth/user-not-found" || err?.code === "auth/invalid-credential") {
      setAlert(true, "Account not found. Please register first.");
      return;
    }
    setAlert(true, err.message);
  }
});

registerForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  const data = Object.fromEntries(new FormData(registerForm).entries());
  if (data.password !== data.confirm_password) {
    setAlert(true, "Passwords do not match.");
    return;
  }
  try {
    await setPersistence(auth, browserLocalPersistence);
    const cred = await createUserWithEmailAndPassword(auth, data.email, data.password);
    await setDoc(doc(db, "users", cred.user.uid), {
      first_name: data.first_name,
      last_name: data.last_name,
      email: data.email,
      gender: data.gender,
      vehicle_type: data.vehicle_type,
      vehicle_model: data.vehicle_model,
      fuel_type: data.fuel_type,
      registration_number: data.registration_number,
      status: "active",
      createdAt: serverTimestamp()
    });
    window.location.href = "web_page.html";
  } catch (err) {
    setAlert(true, err.message);
  }
});

const params = new URLSearchParams(window.location.search);
if (params.get("restricted") === "1") {
  setAlert(true, "Admin has restricted your access. Please contact site admin.");
}

remember.checked = localStorage.getItem(REMEMBER_KEY) !== "0";
if (isNativeApp && launchScreen) {
  launchScreen.classList.add("native");
  setTimeout(() => {
    launchScreen.classList.add("hidden");
  }, 2000);
} else if (launchScreen) {
  launchScreen.remove();
}

onAuthStateChanged(auth, async (user) => {
  if (!user) return;
  try {
    if (user.uid === ADMIN_UID) {
      window.location.href = "admin.html";
      return;
    }
    const snap = await getDoc(doc(db, "users", user.uid));
    if (snap.exists() && snap.data().status === "restricted") {
      await signOut(auth);
      setAlert(true, "Admin has restricted your access. Please contact site admin.");
      return;
    }
    window.location.href = "web_page.html";
  } catch {
    // If profile lookup fails temporarily (network/app resume), keep signed-in flow.
    window.location.href = "web_page.html";
  }
});

switchTab("login");
