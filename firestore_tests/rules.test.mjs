// Firestore security-rules tests. Run from this folder: npm install && npm test
// (needs Java 21+ for firebase-tools 15; starts the local Firestore emulator, never touches the live project).
import { readFileSync } from "node:fs";
import { initializeTestEnvironment, assertSucceeds, assertFails } from "@firebase/rules-unit-testing";
import { doc, getDoc, setDoc, updateDoc, deleteDoc, serverTimestamp } from "firebase/firestore";

const ADMIN = "3ImkJFQsyAMEXPLE6Ipq8nQ0wVs1", PREV = "preview.user.v09@vehiwallet.app";
const seed = async (env) => env.withSecurityRulesDisabled(async (c) => {
  const db = c.firestore();
  await setDoc(doc(db, "users/alice"), { uid: "alice", name: "Alice", status: "restricted" });
  await setDoc(doc(db, "users/carol"), { uid: "carol", name: "Carol" });
  await setDoc(doc(db, "users/bob"), { uid: "bob", status: "active" });
  await setDoc(doc(db, "users/prev"), { uid: "prev", name: "Preview", preview_mode: true, status: "active" });
  for (const col of ["fuel_logs", "service_logs", "other_charges"]) {
    await setDoc(doc(db, `${col}/a1`), { uid: "alice", litres: 10 });
    await setDoc(doc(db, `${col}/b1`), { uid: "bob", litres: 5 });
    await setDoc(doc(db, `${col}/p1`), { uid: "prev", litres: 7 });
  }
});
const as = (env, uid, email) => uid ? env.authenticatedContext(uid, { email: email || `${uid}@example.com` }).firestore() : env.unauthenticatedContext().firestore();
const cases = [
  ["alice reads own profile", true, (e) => getDoc(doc(as(e, "alice"), "users/alice"))],
  ["alice reads bob's profile", false, (e) => getDoc(doc(as(e, "alice"), "users/bob"))],
  ["alice edits own name (status kept)", true, (e) => updateDoc(doc(as(e, "alice"), "users/alice"), { name: "Al" })],
  ["restricted alice un-restricts herself", false, (e) => updateDoc(doc(as(e, "alice"), "users/alice"), { status: "active" })],
  ["profile save adds preview_mode=false", true, (e) => setDoc(doc(as(e, "carol"), "users/carol"), { preview_mode: false, status: "active", name: "C" }, { merge: true })],
  ["user sets own preview_mode=true", false, (e) => setDoc(doc(as(e, "carol"), "users/carol"), { preview_mode: true }, { merge: true })],
  ["new user registers (status active)", true, (e) => setDoc(doc(as(e, "dave"), "users/dave"), { uid: "dave", status: "active" })],
  ["new user registers as preview", false, (e) => setDoc(doc(as(e, "erin"), "users/erin"), { uid: "erin", preview_mode: true })],
  ["web login telemetry (normal user)", true, (e) => setDoc(doc(as(e, "carol"), "users/carol"), { app_last_active_at: serverTimestamp(), app_platform: "web", app_user_agent: "x", app_device_summary: "x", app_last_session_source: "web", app_last_active_source: "web", app_last_active_web_at: serverTimestamp(), updatedAt: serverTimestamp() }, { merge: true })],
  ["web preview login telemetry", true, (e) => setDoc(doc(as(e, "prev", PREV), "users/prev"), { app_last_active_at: serverTimestamp(), app_platform: "web", app_user_agent: "x", app_device_summary: "x", app_last_session_source: "web", app_last_active_source: "web", app_last_active_web_at: serverTimestamp(), updatedAt: serverTimestamp() }, { merge: true })],
  ["android preview login telemetry", true, (e) => setDoc(doc(as(e, "prev", PREV), "users/prev"), { app_last_active_at: serverTimestamp(), app_last_active_source: "app", app_install_id: "i", app_device_summary: "d", app_device_model: "m", app_user_agent: "Native Android App", updatedAt: serverTimestamp(), app_last_active_app_at: serverTimestamp() }, { merge: true })],
  ["preview renames its profile", false, (e) => updateDoc(doc(as(e, "prev", PREV), "users/prev"), { name: "hacked" })],
  ["preview turns off preview_mode", false, (e) => updateDoc(doc(as(e, "prev", PREV), "users/prev"), { preview_mode: false })],
  ["preview deletes its profile", false, (e) => deleteDoc(doc(as(e, "prev", PREV), "users/prev"))],
  ["preview reads its fuel log", true, (e) => getDoc(doc(as(e, "prev", PREV), "fuel_logs/p1"))],
  ["preview creates a fuel log", false, (e) => setDoc(doc(as(e, "prev", PREV), "fuel_logs/p2"), { uid: "prev", litres: 1 })],
  ["preview edits its service log", false, (e) => updateDoc(doc(as(e, "prev", PREV), "service_logs/p1"), { litres: 99 })],
  ["preview deletes its other charge", false, (e) => deleteDoc(doc(as(e, "prev", PREV), "other_charges/p1"))],
  ["alice creates own fuel log", true, (e) => setDoc(doc(as(e, "alice"), "fuel_logs/a2"), { uid: "alice", litres: 3 })],
  ["alice creates a log as bob", false, (e) => setDoc(doc(as(e, "alice"), "fuel_logs/a3"), { uid: "bob", litres: 3 })],
  ["alice edits own service log", true, (e) => updateDoc(doc(as(e, "alice"), "service_logs/a1"), { litres: 11 })],
  ["alice moves own log into bob's", false, (e) => updateDoc(doc(as(e, "alice"), "other_charges/a1"), { uid: "bob" })],
  ["alice reads bob's fuel log", false, (e) => getDoc(doc(as(e, "alice"), "fuel_logs/b1"))],
  ["alice deletes own fuel log", true, (e) => deleteDoc(doc(as(e, "alice"), "fuel_logs/a1"))],
  ["signed-out read", false, (e) => getDoc(doc(as(e, null), "fuel_logs/b1"))],
  ["admin restricts bob", true, (e) => updateDoc(doc(as(e, ADMIN), "users/bob"), { status: "restricted" })],
  ["admin reads bob's log", true, (e) => getDoc(doc(as(e, ADMIN), "fuel_logs/b1"))],
];
const results = {};
for (const label of ["repo"]) {
  const env = await initializeTestEnvironment({ projectId: "demo-vehiwallet", firestore: { host: "127.0.0.1", port: 8085, rules: readFileSync(new URL("../firestore.rules", import.meta.url), "utf8") } });
  results[label] = [];
  for (const [name, allow, fn] of cases) {
    await env.clearFirestore(); await seed(env);
    try { await (allow ? assertSucceeds : assertFails)(fn(env)); results[label].push(true); } catch { results[label].push(false); }
  }
  await env.cleanup();
}
let failed = 0;
cases.forEach(([n, a], i) => {
  const ok = results.repo[i];
  if (!ok) failed++;
  console.log(`${ok ? "PASS" : "FAIL"}  ${a ? "allow" : "deny "}  ${n}`);
});
console.log(`\n${cases.length - failed}/${cases.length} rules scenarios behave as intended`);
process.exit(failed ? 1 : 0);
