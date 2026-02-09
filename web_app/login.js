import { initializeApp } from "https://www.gstatic.com/firebasejs/10.11.1/firebase-app.js";
import { getAuth, signInWithEmailAndPassword } from "https://www.gstatic.com/firebasejs/10.11.1/firebase-auth.js";

const firebaseConfig = {
  apiKey: "AIzaSyAcURt5oESeWiwGSeC7wURpiXU5EzoVrsU",
  authDomain: "fueltrackerapp-39888.firebaseapp.com",
  projectId: "fueltrackerapp-39888",
  storageBucket: "fueltrackerapp-39888.firebasestorage.app",
  messagingSenderId: "117648756158",
  appId: "1:117648756158:web:cfbbaafa805448b7843def"
};

initializeApp(firebaseConfig);
const auth = getAuth();

const form = document.getElementById("login-form");
const alertBox = document.getElementById("login-alert");
const clearBtn = document.getElementById("clear");

const setAlert = (show, msg) => {
  alertBox.textContent = msg || "Invalid username or password.";
  alertBox.style.display = show ? "block" : "none";
};

const resolveEmail = (value) => {
  const trimmed = value.trim();
  if (!trimmed) return trimmed;
  return trimmed.includes("@") ? trimmed : `${trimmed}@fueltracker.local`;
};

form.addEventListener("submit", async (e) => {
  e.preventDefault();
  const data = Object.fromEntries(new FormData(form).entries());
  const email = resolveEmail(data.username || "");
  try {
    await signInWithEmailAndPassword(auth, email, data.password || "");
    window.location.href = "admin.html";
  } catch (err) {
    setAlert(true, err.message);
  }
});

clearBtn.addEventListener("click", () => {
  form.reset();
  setAlert(false);
});

const params = new URLSearchParams(window.location.search);
if (params.get("not_admin") === "1") {
  setAlert(true, "Admin access only. Please sign in with admin credentials.");
}

setAlert(false);
