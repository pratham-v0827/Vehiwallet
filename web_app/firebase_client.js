import { initializeApp, getApps, getApp } from "https://www.gstatic.com/firebasejs/10.11.1/firebase-app.js";
import {
  initializeAuth,
  browserLocalPersistence,
  browserSessionPersistence,
  indexedDBLocalPersistence
} from "https://www.gstatic.com/firebasejs/10.11.1/firebase-auth.js";
import { getFirestore } from "https://www.gstatic.com/firebasejs/10.11.1/firebase-firestore.js";

export const firebaseConfig = {
  apiKey: "AIzaSyAcURt5oESeWiwGSeC7wURpiXU5EzoVrsU",
  authDomain: "fueltrackerapp-39888.firebaseapp.com",
  projectId: "fueltrackerapp-39888",
  storageBucket: "fueltrackerapp-39888.firebasestorage.app",
  messagingSenderId: "117648756158",
  appId: "1:117648756158:web:cfbbaafa805448b7843def"
};

export const ADMIN_UID = "3ImkJFQsyAMEXPLE6Ipq8nQ0wVs1";

const app = getApps().length ? getApp() : initializeApp(firebaseConfig);
const auth = initializeAuth(app, {
  persistence: [indexedDBLocalPersistence, browserLocalPersistence, browserSessionPersistence]
});
const db = getFirestore(app);

export { app, auth, db };

