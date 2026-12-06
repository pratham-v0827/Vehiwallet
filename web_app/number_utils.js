// Number helpers for values read from Firestore.
// Number(null) and Number("") are 0, which made missing mileage show as "0.00 km/L" and
// dragged averages down. Treat null, undefined, blank strings and non-finite values as missing.

export const finiteOrNull = (value) => {
  if (value === null || value === undefined) return null;
  if (typeof value === "string" && value.trim() === "") return null;
  if (typeof value === "boolean") return null;
  const number = Number(value);
  return Number.isFinite(number) ? number : null;
};

export const averageOf = (values) => {
  const present = values.map(finiteOrNull).filter((v) => v !== null);
  return present.length ? present.reduce((a, b) => a + b, 0) / present.length : null;
};
