import test from "node:test";
import assert from "node:assert/strict";
import { parseMspt, parseTps } from "./metrics.mjs";

test("parses Paper four-field MSPT output without confusing min with p95", () => {
  assert.deepEqual(parseMspt("MSPT (min/median/95th percentile/max): 0.05/0.07/0.10/0.11"), {
    min: 0.05, median: 0.07, p95: 0.10, max: 0.11
  });
});

test("parses colored Paper MSPT output", () => {
  assert.deepEqual(parseMspt("§aMSPT: §f1.00/2.00/3.00/4.00"), {
    min: 1, median: 2, p95: 3, max: 4
  });
});

test("supports legacy three-field MSPT output conservatively", () => {
  assert.deepEqual(parseMspt("MSPT: 1.00/2.00/4.00"), {
    min: 1, median: null, p95: 2, max: 4
  });
});

test("rejects missing or malformed MSPT data", () => {
  assert.equal(parseMspt("MSPT unavailable"), null);
  assert.equal(parseMspt("1/2"), null);
});

test("parses TPS from Paper's labelled response", () => {
  assert.equal(parseTps("TPS from last 1m, 5m, 15m: 20.0, 19.9, 19.8"), 20);
  assert.equal(parseTps("TPS: unavailable"), null);
});
