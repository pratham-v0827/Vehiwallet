// HTML escaping for values interpolated into innerHTML templates.
// Every value that comes from Firestore, the user, or a third-party API (station names,
// notes, categories, names, emails, feedback text) must pass through escapeHtml before it
// is placed inside an HTML string. Prefer textContent when no markup is needed.

const HTML_ESCAPES = {
  "&": "&amp;",
  "<": "&lt;",
  ">": "&gt;",
  '"': "&quot;",
  "'": "&#39;",
  "`": "&#96;"
};

export const escapeHtml = (value) => {
  if (value === null || value === undefined) return "";
  return String(value).replace(/[&<>"'`]/g, (char) => HTML_ESCAPES[char]);
};
