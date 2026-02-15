import {
  addDoc,
  collection,
  doc,
  getDoc,
  getDocs,
  query,
  serverTimestamp,
  Timestamp,
  where
} from "https://www.gstatic.com/firebasejs/10.11.1/firebase-firestore.js";
import { auth, db } from "./firebase_client.js";
import { bindProfileAndLogout, bindShellMenu, money, requireUser } from "./session_utils.js";

bindShellMenu();
bindProfileAndLogout();

const logList = document.getElementById("log-list");
const form = document.getElementById("fuel-form");
const mileageModeNote = document.getElementById("mileage-mode-note");
const mileageNote = document.getElementById("mileage-note");
const meterLevelField = document.getElementById("meter-level-field");
const locationHint = document.getElementById("location-hint");
const fuelLogLimitNote = document.getElementById("fuel-log-limit-note");

let currentUser = null;
let currentProfile = null;
let currentSettings = { mileage_method: "full_tank", fuel_gauge_trigger: "1", gauge_trigger_enabled: true };
let cachedLogs = [];
let uiFillupsDisplayLimit = 20;

const clampFillupsLimit = (value) => {
  const n = Number(value);
  if (!Number.isFinite(n)) return 20;
  if (n < 10) return 10;
  if (n > 50) return 50;
  return [10, 20, 30, 50].includes(n) ? n : 20;
};

const setLocationHint = (message, isWarning = false) => {
  locationHint.textContent = message || "";
  locationHint.classList.toggle("warning", Boolean(isWarning && message));
};

const toEpoch = (value) => {
  if (!value) return 0;
  if (typeof value === "number") return value;
  if (typeof value === "string") {
    const parsed = Date.parse(value);
    return Number.isFinite(parsed) ? parsed : 0;
  }
  if (value?.seconds) return value.seconds * 1000;
  if (typeof value?.toDate === "function") return value.toDate().getTime();
  return 0;
};

const toMillis = (entry) => toEpoch(entry?.date) || toEpoch(entry?.createdAt);

function renderMode() {
  const mode = currentSettings?.mileage_method || "full_tank";
  if (mode === "gauge") {
    const enabled = currentSettings.gauge_trigger_enabled !== false;
    mileageModeNote.textContent = enabled
      ? `Mileage mode: Fuel Meter Gauging (trigger ${currentSettings.fuel_gauge_trigger || "1"} bar)`
      : "Mileage mode: Fuel Meter Gauging (trigger disabled)";
  } else {
    mileageModeNote.textContent = "Mileage mode: Full Tank (default)";
  }
  meterLevelField.style.display = "block";
}

async function loadSettings() {
  const snap = await getDoc(doc(db, "users", currentUser.uid));
  if (snap.exists()) {
    currentProfile = snap.data();
    currentSettings = {
      mileage_method: currentProfile?.mileage_method || "full_tank",
      fuel_gauge_trigger: currentProfile?.fuel_gauge_trigger || "1",
      gauge_trigger_enabled: currentProfile?.gauge_trigger_enabled !== false
    };
    uiFillupsDisplayLimit = clampFillupsLimit(currentProfile?.ui_fillups_display_limit);
  }
  renderMode();
}

async function loadLogs() {
  const q = query(collection(db, "fuel_logs"), where("uid", "==", currentUser.uid));
  const snap = await getDocs(q);
  cachedLogs = snap.docs.map((d) => ({ id: d.id, ...d.data() })).sort((a, b) => toMillis(b) - toMillis(a));
  const displayLimit = clampFillupsLimit(uiFillupsDisplayLimit);
  if (fuelLogLimitNote) {
    fuelLogLimitNote.textContent = `Showing last ${displayLimit} entries (most recent first).`;
  }

  logList.innerHTML = "";
  if (!cachedLogs.length) {
    logList.innerHTML = `<div class="empty-state">No fuel logs yet.</div>`;
    return;
  }

  cachedLogs.slice(0, displayLimit).forEach((d) => {
    const date = d.date?.seconds ? new Date(d.date.seconds * 1000) : null;
    const mileageText = Number.isFinite(Number(d.mileage_value)) ? `${Number(d.mileage_value).toFixed(2)} km/L` : "NA";
    const div = document.createElement("div");
    div.className = "entry";
    div.innerHTML = `
      <h3>${d.fuel_type || "Fuel"} · ${d.location || "Location"}</h3>
      <div class="entry-grid">
        <span><strong>Date</strong> ${date ? date.toLocaleString() : "—"}</span>
        <span><strong>Odometer</strong> ${d.odometer_reading ?? "—"} km</span>
        <span><strong>Volume</strong> ${d.fuel_volume ?? "—"} L</span>
        <span><strong>Total</strong> ${money(d.fuel_total_cost)}</span>
        <span><strong>Mileage</strong> ${mileageText}</span>
        <span><strong>Meter</strong> ${Number.isFinite(Number(d.meter_level)) ? Number(d.meter_level) : "NA"} bar</span>
        <span><strong>Mode</strong> ${d.mileage_method || "full_tank"}</span>
      </div>
      <button type="button" class="edit-btn" data-id="${d.id}">Prefill</button>
    `;
    logList.appendChild(div);
  });
}

function prefillById(id) {
  const d = cachedLogs.find((x) => x.id === id);
  if (!d) return;
  form.odometer_reading.value = d.odometer_reading || "";
  form.fuel_volume.value = d.fuel_volume || "";
  form.fuel_price.value = d.fuel_price || "";
  form.fuel_total_cost.value = d.fuel_total_cost || "";
  form.fuel_type.value = d.fuel_type || "";
  form.location.value = d.location || "";
  form.notes.value = d.notes || "";
  form.full_tank.checked = d.full_tank === true;
  form.meter_level.value = Number.isFinite(Number(d.meter_level)) ? String(Number(d.meter_level)) : "";
  window.scrollTo({ top: 0, behavior: "smooth" });
}

function distanceMeters(lat1, lon1, lat2, lon2) {
  const toRad = (v) => (v * Math.PI) / 180;
  const r = 6371000;
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);
  const a = Math.sin(dLat / 2) ** 2 + Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) ** 2;
  return 2 * r * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
}

async function fetchWithTimeout(url, options = {}, timeoutMs = 12000) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    return await fetch(url, { ...options, signal: controller.signal });
  } finally {
    clearTimeout(timer);
  }
}

const compact = (...parts) => parts.map((v) => String(v || "").trim()).filter(Boolean);

async function reverseGeocodeLocality(lat, lon) {
  const url = new URL("https://nominatim.openstreetmap.org/reverse");
  url.searchParams.set("format", "jsonv2");
  url.searchParams.set("lat", String(lat));
  url.searchParams.set("lon", String(lon));
  url.searchParams.set("addressdetails", "1");
  const res = await fetchWithTimeout(url.toString(), { headers: { Accept: "application/json" } }, 10000);
  if (!res.ok) return "";
  const data = await res.json();
  const addr = data?.address || {};
  return compact(addr.suburb || addr.neighbourhood || addr.village || addr.town, addr.city || addr.town || addr.village).join(", ");
}

async function findNearestPetrolPump(lat, lon) {
  const queryText = `
[out:json][timeout:25];
(
  node["amenity"="fuel"](around:10000,${lat},${lon});
  way["amenity"="fuel"](around:10000,${lat},${lon});
  relation["amenity"="fuel"](around:10000,${lat},${lon});
);
out center tags;`;

  const endpoints = [
    "https://overpass-api.de/api/interpreter",
    "https://lz4.overpass-api.de/api/interpreter",
    "https://overpass.kumi.systems/api/interpreter"
  ];

  let elements = [];
  for (const endpoint of endpoints) {
    try {
      const response = await fetchWithTimeout(endpoint, {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8" },
        body: new URLSearchParams({ data: queryText }).toString()
      }, 13000);
      if (!response.ok) continue;
      const data = await response.json();
      const rows = Array.isArray(data?.elements) ? data.elements : [];
      if (rows.length) {
        elements = rows;
        break;
      }
    } catch {
      // try next
    }
  }

  if (!elements.length) return null;

  const nearest = elements
    .map((item) => {
      const itemLat = item.lat ?? item.center?.lat;
      const itemLon = item.lon ?? item.center?.lon;
      if (typeof itemLat !== "number" || typeof itemLon !== "number") return null;
      return { item, itemLat, itemLon, dMeters: distanceMeters(lat, lon, itemLat, itemLon) };
    })
    .filter(Boolean)
    .sort((a, b) => a.dMeters - b.dMeters)[0];

  if (!nearest) return null;
  const tags = nearest.item.tags || {};
  let label = (tags.name || [tags.brand, tags.operator].filter(Boolean).join(" ").trim() || "Fuel Pump").trim();
  const locality = compact(tags["addr:suburb"] || tags["addr:neighbourhood"], tags["addr:city"] || tags["addr:town"]).join(", ");
  if (locality) label = `${label}, ${locality}`;
  if (label === "Fuel Pump" || !label.includes(",")) {
    const fallback = await reverseGeocodeLocality(nearest.itemLat, nearest.itemLon).catch(() => "");
    if (fallback) label = `${label}, ${fallback}`;
  }

  return { name: label, distance: nearest.dMeters };
}

function computeMileage(newEntry, logs) {
  const method = currentSettings?.mileage_method || "full_tank";
  const sortedAsc = [...logs].sort((a, b) => toMillis(a) - toMillis(b));

  if (method === "full_tank") {
    if (!newEntry.full_tank) return null;
    const lastFull = [...sortedAsc].reverse().find((x) => x.full_tank === true && Number.isFinite(Number(x.odometer_reading)));
    if (!lastFull) return null;

    const lastTime = toMillis(lastFull);
    const litersSince = sortedAsc
      .filter((x) => toMillis(x) > lastTime)
      .reduce((s, x) => s + Number(x.fuel_volume || 0), 0) + Number(newEntry.fuel_volume || 0);

    const odoDiff = Number(newEntry.odometer_reading) - Number(lastFull.odometer_reading || 0);
    if (odoDiff <= 0 || litersSince <= 0) return null;
    return odoDiff / litersSince;
  }

  if (currentSettings?.gauge_trigger_enabled === false) return null;
  const trigger = Number(currentSettings?.fuel_gauge_trigger || 1);
  const meter = Number(newEntry.meter_level);
  if (!Number.isFinite(meter) || meter !== trigger) return null;

  const lastTrigger = [...sortedAsc].reverse().find((x) => Number(x.meter_level) === trigger && Number.isFinite(Number(x.odometer_reading)));
  if (!lastTrigger) return null;

  const lastTime = toMillis(lastTrigger);
  const litersSince = sortedAsc
    .filter((x) => toMillis(x) > lastTime)
    .reduce((s, x) => s + Number(x.fuel_volume || 0), 0) + Number(newEntry.fuel_volume || 0);

  const odoDiff = Number(newEntry.odometer_reading) - Number(lastTrigger.odometer_reading || 0);
  if (odoDiff <= 0 || litersSince <= 0) return null;
  return odoDiff / litersSince;
}

function bindForm() {
  const totalInput = form.fuel_total_cost;
  let manualTotal = false;
  totalInput.addEventListener("input", () => { manualTotal = true; });

  const recalc = () => {
    const vol = parseFloat(form.fuel_volume.value || 0);
    const price = parseFloat(form.fuel_price.value || 0);
    if (!manualTotal && vol && price) {
      totalInput.value = (vol * price).toFixed(2);
    }
  };

  form.fuel_volume.addEventListener("input", recalc);
  form.fuel_price.addEventListener("input", recalc);

  document.getElementById("recalc").addEventListener("click", () => {
    manualTotal = false;
    recalc();
  });

  document.getElementById("locate").addEventListener("click", () => {
    if (!navigator.geolocation) {
      setLocationHint("Geolocation is not supported on this device.", true);
      return;
    }

    setLocationHint("Locating nearest petrol pump...");
    navigator.geolocation.getCurrentPosition(async (pos) => {
      const lat = pos.coords.latitude;
      const lon = pos.coords.longitude;
      try {
        const pump = await findNearestPetrolPump(lat, lon);
        if (!pump) {
          form.location.value = `Lat ${lat.toFixed(5)}, Lon ${lon.toFixed(5)}`;
          setLocationHint("No petrol pump found within 10km. Saved current coordinates.", true);
          return;
        }
        form.location.value = pump.name;
        if (pump.distance > 200) {
          setLocationHint(`Far away from petrol pump. Nearest one (${pump.name}) mapped at ${Math.round(pump.distance)}m.`, true);
        } else {
          setLocationHint(`Nearest petrol pump mapped: ${pump.name} (${Math.round(pump.distance)}m).`);
        }
      } catch {
        form.location.value = `Lat ${lat.toFixed(5)}, Lon ${lon.toFixed(5)}`;
        setLocationHint("Could not map nearest petrol pump from providers. Saved coordinates.", true);
      }
    }, () => {
      setLocationHint("Location permission denied. Please allow location access.", true);
    }, { enableHighAccuracy: true, timeout: 15000, maximumAge: 0 });
  });

  form.addEventListener("submit", async (e) => {
    e.preventDefault();

    const data = Object.fromEntries(new FormData(form).entries());
    if (data.meter_level !== "" && !Number.isInteger(Number(data.meter_level))) {
      alert("Fuel meter level must be an integer value like 1, 2, 3.");
      return;
    }
    const customDate = data.date_local ? new Date(data.date_local) : null;
    const entry = {
      uid: currentUser.uid,
      user_email: currentUser.email || "",
      user_name: document.getElementById("user-name")?.textContent || "",
      odometer_reading: Number(data.odometer_reading),
      fuel_volume: Number(data.fuel_volume),
      fuel_price: Number(data.fuel_price),
      fuel_total_cost: Number(data.fuel_total_cost),
      fuel_type: data.fuel_type,
      location: data.location,
      notes: data.notes || "",
      date: customDate ? Timestamp.fromDate(customDate) : serverTimestamp(),
      full_tank: data.full_tank === "on",
      meter_level: data.meter_level === "" ? null : Number(data.meter_level),
      mileage_method: currentSettings.mileage_method || "full_tank"
    };

    const mileage = computeMileage(entry, cachedLogs);
    entry.mileage_value = Number.isFinite(Number(mileage)) ? Number(mileage.toFixed(3)) : null;

    await addDoc(collection(db, "fuel_logs"), entry);
    mileageNote.textContent = `Mileage: ${entry.mileage_value ? `${entry.mileage_value.toFixed(2)} km/L` : "NA"}`;
    form.reset();
    manualTotal = false;
    await loadLogs();
    alert("Fuel log added successfully!");
  });

  logList.addEventListener("click", (e) => {
    if (!e.target.matches(".edit-btn")) return;
    prefillById(e.target.getAttribute("data-id"));
  });
}

requireUser(async ({ user, profile }) => {
  currentUser = user;
  currentProfile = profile;
  await loadSettings();
  bindForm();
  await loadLogs();
});

