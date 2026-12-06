import {
  addDoc,
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  query,
  serverTimestamp,
  Timestamp,
  updateDoc,
  where
} from "https://www.gstatic.com/firebasejs/10.11.1/firebase-firestore.js";
import { auth, db } from "./firebase_client.js";
import { bindProfileAndLogout, bindShellMenu, isPreviewProfile, money, requireUser, showToast } from "./session_utils.js";
import { escapeHtml } from "./html_utils.js";
import { finiteOrNull } from "./number_utils.js";

bindShellMenu();
bindProfileAndLogout();

const logList = document.getElementById("log-list");
const form = document.getElementById("fuel-form");
const mileageModeNote = document.getElementById("mileage-mode-note");
const mileageNote = document.getElementById("mileage-note");
const meterLevelField = document.getElementById("meter-level-field");
const locationHint = document.getElementById("location-hint");
const fuelLogLimitNote = document.getElementById("fuel-log-limit-note");
const isNativeApp = Boolean(window.Capacitor?.isNativePlatform?.());

let currentUser = null;
let currentProfile = null;
let previewMode = false;
let currentSettings = { mileage_method: "full_tank", fuel_gauge_trigger: "1", gauge_trigger_enabled: true };
let cachedLogs = [];
let uiFillupsDisplayLimit = 20;
let editingId = null;
let lastEditedField = null;
const historyFilters = { search: "", station: "", from: "", to: "" };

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

const safe = (value) => escapeHtml(value ?? "—");
const numberText = (value, digits = 2) => finiteOrNull(value) !== null ? finiteOrNull(value).toFixed(digits) : "—";
const dateValue = (entry) => {
  const millis = toMillis(entry);
  return millis ? new Date(millis) : null;
};
const matchesHistory = (entry) => {
  const date = dateValue(entry);
  const haystack = [entry.location, entry.fuel_type, entry.notes, date?.toLocaleDateString(), date?.toISOString()].map((v) => String(v ?? "")).join(" ").toLowerCase();
  if (historyFilters.search && !haystack.includes(historyFilters.search.toLowerCase())) return false;
  if (historyFilters.station && String(entry.location ?? "") !== historyFilters.station) return false;
  if (historyFilters.from && (!date || date < new Date(`${historyFilters.from}T00:00:00`))) return false;
  if (historyFilters.to && (!date || date > new Date(`${historyFilters.to}T23:59:59.999`))) return false;
  return true;
};

function renderHistory() {
  const filtered = cachedLogs.filter(matchesHistory);
  logList.innerHTML = "";
  if (!cachedLogs.length) {
    logList.innerHTML = `<div class="empty-state"><strong>No fuel entries yet.</strong><br><span>Add your first refill to start building a reliable history.</span></div>`;
    return;
  }
  if (!filtered.length) {
    const hasFilters = Object.values(historyFilters).some(Boolean);
    logList.innerHTML = `<div class="empty-state"><strong>${historyFilters.search ? "No fuel logs match your search." : "No fuel logs match the selected filters."}</strong><br><button class="ghost" type="button" id="empty-reset">Clear filters</button></div>`;
    document.getElementById("empty-reset")?.addEventListener("click", resetFilters);
    return;
  }
  const displayLimit = clampFillupsLimit(uiFillupsDisplayLimit);
  filtered.slice(0, displayLimit).forEach((d) => {
    const date = dateValue(d);
    const div = document.createElement("div");
    div.className = "entry";
    div.innerHTML = `<div class="entry-heading"><div><h3>${safe(d.fuel_type || "Fuel")} · ${safe(d.location || "Station unavailable")}</h3><span class="note">${date ? safe(date.toLocaleString()) : "Date unavailable"}</span></div><div class="entry-actions"><button type="button" class="ghost edit-btn" data-id="${safe(d.id)}">Edit</button><button type="button" class="danger-btn delete-btn" data-id="${safe(d.id)}">Delete</button></div></div>
      <div class="entry-grid"><span><strong>Odometer</strong>${numberText(d.odometer_reading, 1)} km</span><span><strong>Volume</strong>${numberText(d.fuel_volume, 3)} L</span><span><strong>Price/L</strong>${money(d.fuel_price)}</span><span><strong>Total</strong>${money(d.fuel_total_cost)}</span><span><strong>Mileage</strong>${finiteOrNull(d.mileage_value) !== null ? `${numberText(d.mileage_value)} km/L` : "—"}</span><span><strong>Fuel level</strong>${safe(d.meter_level)} → ${safe(d.meter_level_after)}</span><span><strong>Full tank</strong>${d.full_tank === true ? "Yes" : "No"}</span></div>${d.notes ? `<p class="note entry-notes">${safe(d.notes)}</p>` : ""}`;
    logList.appendChild(div);
  });
}

function updateStationOptions() {
  const select = document.getElementById("station-filter");
  if (!select) return;
  const stations = [...new Set(cachedLogs.map((entry) => String(entry.location ?? "").trim()).filter(Boolean))].sort();
  select.innerHTML = `<option value="">All stations</option>${stations.map((station) => `<option value="${safe(station)}">${safe(station)}</option>`).join("")}`;
  select.value = historyFilters.station;
}

async function loadLogs() {
  const q = query(collection(db, "fuel_logs"), where("uid", "==", currentUser.uid));
  const snap = await getDocs(q);
  cachedLogs = snap.docs.map((d) => ({ id: d.id, ...d.data() })).sort((a, b) => toMillis(b) - toMillis(a));
  const displayLimit = clampFillupsLimit(uiFillupsDisplayLimit);
  if (fuelLogLimitNote) {
    fuelLogLimitNote.textContent = `Showing last ${displayLimit} entries (most recent first).`;
  }

  updateStationOptions();
  renderHistory();
}

function prefillById(id) {
  const d = cachedLogs.find((x) => x.id === id);
  if (!d) return;
  editingId = id;
  form.querySelector('[type="submit"]').textContent = "Save changes";
  form.odometer_reading.value = d.odometer_reading ?? "";
  form.fuel_volume.value = d.fuel_volume ?? "";
  form.fuel_price.value = d.fuel_price ?? "";
  form.fuel_total_cost.value = d.fuel_total_cost ?? "";
  form.fuel_type.value = d.fuel_type || "";
  form.location.value = d.location || "";
  form.notes.value = d.notes || "";
  form.full_tank.checked = d.full_tank === true;
  // Number(null) is 0: a missing level must stay blank so an edit does not write 0 over it.
  const levelText = (value) => value === null || value === undefined || String(value).trim() === "" || !Number.isFinite(Number(value)) ? "" : String(Number(value));
  form.meter_level.value = levelText(d.meter_level);
  form.meter_level_after.value = levelText(d.meter_level_after);
  const date = dateValue(d);
  form.date_local.value = date ? new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 16) : "";
  mileageNote.textContent = `Editing ${date ? date.toLocaleDateString() : "fuel entry"}`;
  window.scrollTo({ top: 0, behavior: "smooth" });
}

function resetForm() {
  editingId = null;
  form.reset();
  form.querySelector('[type="submit"]').textContent = "Save Entry";
  document.getElementById("form-error").textContent = "";
  mileageNote.textContent = "Mileage: —";
}

function resetFilters() {
  Object.keys(historyFilters).forEach((key) => { historyFilters[key] = ""; });
  document.getElementById("history-search").value = "";
  document.getElementById("station-filter").value = "";
  document.getElementById("date-from").value = "";
  document.getElementById("date-to").value = "";
  renderHistory();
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

function recalculateAllLogs(logs) {
  const ordered = [...logs].sort((a, b) => toMillis(a) - toMillis(b) || String(a.id || "").localeCompare(String(b.id || "")));
  return ordered.map((entry, index) => {
    const prior = ordered.slice(0, index);
    let mileage = null;
    if ((entry.mileage_method || currentSettings.mileage_method) === "full_tank") {
      const anchor = [...prior].reverse().find((item) => item.full_tank === true && Number.isFinite(Number(item.odometer_reading)));
      if (anchor) {
        const liters = ordered.slice(ordered.indexOf(anchor) + 1, index + 1).reduce((sum, item) => sum + Number(item.fuel_volume || 0), 0);
        const distance = Number(entry.odometer_reading) - Number(anchor.odometer_reading);
        if (distance > 0 && liters > 0 && entry.full_tank) mileage = distance / liters;
      }
    } else if (currentSettings.gauge_trigger_enabled !== false) {
      const trigger = Number(currentSettings.fuel_gauge_trigger || 1);
      const anchor = [...prior].reverse().find((item) => Number(item.meter_level) === trigger);
      if (anchor && Number(entry.meter_level) === trigger) {
        const liters = ordered.slice(ordered.indexOf(anchor) + 1, index + 1).reduce((sum, item) => sum + Number(item.fuel_volume || 0), 0);
        const distance = Number(entry.odometer_reading) - Number(anchor.odometer_reading);
        if (distance > 0 && liters > 0) mileage = distance / liters;
      }
    }
    return { ...entry, mileage_value: Number.isFinite(mileage) ? Number(mileage.toFixed(3)) : null };
  });
}

async function persistRecalculatedLogs(logs) {
  const updated = recalculateAllLogs(logs);
  await Promise.all(updated.filter((entry) => entry.id).map((entry) => updateDoc(doc(db, "fuel_logs", entry.id), { mileage_value: entry.mileage_value })));
  cachedLogs = updated.sort((a, b) => toMillis(b) - toMillis(a));
}

function bindForm() {
  const syncPricing = (field) => {
    lastEditedField = field;
    const volume = Number(form.fuel_volume.value);
    const price = Number(form.fuel_price.value);
    const total = Number(form.fuel_total_cost.value);
    const valid = (value) => Number.isFinite(value) && value > 0;
    if (field === "volume" && valid(volume)) {
      if (valid(price)) form.fuel_total_cost.value = (volume * price).toFixed(2);
      else if (valid(total)) form.fuel_price.value = (total / volume).toFixed(2);
    } else if (field === "price" && valid(price)) {
      if (valid(volume)) form.fuel_total_cost.value = (volume * price).toFixed(2);
      else if (valid(total)) form.fuel_volume.value = (total / price).toFixed(3);
    } else if (field === "total" && valid(total)) {
      if (valid(volume)) form.fuel_price.value = (total / volume).toFixed(2);
      else if (valid(price)) form.fuel_volume.value = (total / price).toFixed(3);
    }
  };
  form.fuel_volume.addEventListener("input", () => syncPricing("volume"));
  form.fuel_price.addEventListener("input", () => syncPricing("price"));
  form.fuel_total_cost.addEventListener("input", () => syncPricing("total"));

  const locateNow = () => {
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
  };

  document.getElementById("locate").addEventListener("click", locateNow);
  document.getElementById("maps-search").addEventListener("click", () => {
    const locationText = String(form.location.value || "").trim();
    const query = locationText || "nearest petrol pump";
    window.open(`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(query)}`, "_blank");
  });

  if (isNativeApp && !String(form.location.value || "").trim()) {
    // On app fuel-page open: request location and auto-map nearest pump if location is empty.
    setTimeout(() => {
      locateNow();
    }, 500);
  }

  form.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (previewMode) {
      showToast("Not available in preview mode. Please login/register.", true);
      return;
    }

    const data = Object.fromEntries(new FormData(form).entries());
    const error = document.getElementById("form-error");
    const required = [["odometer_reading", "Enter the odometer reading."], ["fuel_volume", "Enter the fuel volume."], ["fuel_price", "Enter the fuel price per litre."], ["fuel_total_cost", "Enter the total fuel cost."], ["fuel_type", "Enter the fuel type."], ["date_local", "Choose the date and time."], ["location", "Enter the fuel station or location."], ["meter_level", "Enter the fuel level before filling."]];
    const missing = required.find(([key]) => !String(data[key] ?? "").trim());
    const numbers = ["odometer_reading", "fuel_volume", "fuel_price", "fuel_total_cost", "meter_level", "meter_level_after"];
    const invalidNumber = numbers.find((key) => data[key] !== "" && !Number.isFinite(Number(data[key])));
    const invalidRange = ["fuel_volume", "fuel_price", "fuel_total_cost"].find((key) => Number(data[key]) <= 0);
    const invalidLevel = ["meter_level", "meter_level_after"].find((key) => String(data[key] ?? "").trim() !== "" && (!Number.isInteger(Number(data[key])) || Number(data[key]) < 0 || Number(data[key]) > 12));
    if (missing || invalidNumber || invalidRange || invalidLevel) {
      error.textContent = missing?.[1] || (invalidLevel ? "Fuel levels must be whole numbers from 0 to 12." : "Enter valid positive numbers for volume, price and total cost.");
      return;
    }
    const customDate = data.date_local ? new Date(data.date_local) : null;
    const original = editingId ? cachedLogs.find((log) => log.id === editingId) : null;
    const locationText = String(data.location || "").trim();
    // The Android app reads station_name/station_address first; keep them in step when the station text changes.
    const stationChanged = !original || locationText !== String(original.location ?? "").trim();
    const stationFields = stationChanged ? {
      station_name: locationText, station_address: "", station_street: "", station_area: "", station_city: "", station_state: "",
      station_pincode: "", station_lat: null, station_lon: null, location_accuracy_m: null, station_osm_id: ""
    } : {};
    const entry = {
      uid: currentUser.uid,
      user_email: currentUser.email || "",
      user_name: document.getElementById("user-name")?.textContent || "",
      odometer_reading: Number(data.odometer_reading),
      fuel_volume: Number(data.fuel_volume),
      fuel_price: Number(data.fuel_price),
      fuel_total_cost: Number(data.fuel_total_cost),
      fuel_type: data.fuel_type,
      location: locationText,
      ...stationFields,
      notes: data.notes || "",
      date: customDate ? Timestamp.fromDate(customDate) : serverTimestamp(),
      full_tank: data.full_tank === "on",
      meter_level: data.meter_level === "" ? null : Number(data.meter_level),
      meter_level_after: String(data.meter_level_after ?? "").trim() === "" ? (original?.meter_level_after ?? null) : Number(data.meter_level_after),
      // An edit keeps the method the entry was recorded with (as the Android app does);
      // only new entries take the current setting.
      mileage_method: original?.mileage_method || currentSettings.mileage_method || "full_tank"
    };
    const wasEditing = Boolean(editingId);
    const saved = wasEditing ? await updateDoc(doc(db, "fuel_logs", editingId), entry) : await addDoc(collection(db, "fuel_logs"), entry);
    if (!editingId) entry.id = saved.id;
    await persistRecalculatedLogs([...cachedLogs.filter((log) => log.id !== editingId), entry]);
    resetForm();
    await loadLogs();
    showToast(wasEditing ? "Fuel log updated." : "Fuel log added successfully.");
  });

  logList.addEventListener("click", async (e) => {
    const id = e.target.getAttribute("data-id");
    if (e.target.matches(".edit-btn")) prefillById(id);
    if (e.target.matches(".delete-btn") && previewMode) {
      showToast("Not available in preview mode. Please login/register.", true);
      return;
    }
    if (e.target.matches(".delete-btn") && confirm("Delete this fuel log?")) {
      await deleteDoc(doc(db, "fuel_logs", id));
      await persistRecalculatedLogs(cachedLogs.filter((log) => log.id !== id));
      await loadLogs();
      showToast("Fuel log deleted.");
    }
  });

  const bindFilter = (id, key) => document.getElementById(id)?.addEventListener("input", (event) => { historyFilters[key] = event.target.value; renderHistory(); });
  bindFilter("history-search", "search"); bindFilter("station-filter", "station"); bindFilter("date-from", "from"); bindFilter("date-to", "to");
  document.getElementById("reset-filters")?.addEventListener("click", resetFilters);
}

requireUser(async ({ user, profile }) => {
  currentUser = user;
  currentProfile = profile;
  previewMode = isPreviewProfile(profile);
  await loadSettings();
  bindForm();
  await loadLogs();
});

