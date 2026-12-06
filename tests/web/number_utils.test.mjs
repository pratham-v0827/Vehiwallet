// Unit tests for web_app/number_utils.js (run with: node --test tests/web/*.test.mjs)
import { test } from "node:test";
import assert from "node:assert/strict";
import { averageOf, finiteOrNull } from "../../web_app/number_utils.js";

test("missing values are null, not 0", () => {
  for (const missing of [null, undefined, "", "   ", "abc", NaN, Infinity, true, false, {}]) {
    assert.equal(finiteOrNull(missing), null, `expected null for ${String(missing)}`);
  }
});

test("real numbers, including 0 and numeric strings, are kept", () => {
  assert.equal(finiteOrNull(0), 0);
  assert.equal(finiteOrNull("0"), 0);
  assert.equal(finiteOrNull(30.769), 30.769);
  assert.equal(finiteOrNull(" 12.5 "), 12.5);
  assert.equal(finiteOrNull(-3), -3);
});

test("average skips missing mileage (audit vector G4)", () => {
  // Stored mileage 30, null, null: the dashboard used to show 10.00 km/L average.
  assert.equal(averageOf([30, null, null]), 30);
  assert.equal(averageOf([30, undefined, 20]), 25);
});

test("average of nothing is null so the UI can show NA", () => {
  assert.equal(averageOf([]), null);
  assert.equal(averageOf([null, ""]), null);
});
