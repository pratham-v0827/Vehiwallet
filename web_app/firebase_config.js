// Firebase project settings for the web app. To run your own copy, replace these values
// with your Firebase project's web app config (Firebase console > Project settings > Your apps)
// and set ADMIN_UID to your admin account's UID. See README > Self-hosting.
//
// These values are public identifiers, not secrets: access is enforced by firestore.rules.
export const firebaseConfig = {
  apiKey: "AIzaSyAcURt5oESeWiwGSeC7wURpiXU5EzoVrsU",
  authDomain: "fueltrackerapp-39888.firebaseapp.com",
  projectId: "fueltrackerapp-39888",
  storageBucket: "fueltrackerapp-39888.firebasestorage.app",
  messagingSenderId: "117648756158",
  appId: "1:117648756158:web:cfbbaafa805448b7843def"
};

export const ADMIN_UID = "3ImkJFQsyAMEXPLE6Ipq8nQ0wVs1";

// Shared read-only demo account behind the "Preview Mode" button. Its password is public by
// design; firestore.rules keeps this account read-only.
export const PREVIEW_EMAIL = "preview.user.v09@vehiwallet.app";
export const PREVIEW_PASSWORD = "Dummy@12345";
