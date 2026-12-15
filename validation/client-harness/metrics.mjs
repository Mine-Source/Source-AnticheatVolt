export function parseTps(value) {
  const source = String(value ?? "");
  const tail = source.slice(source.lastIndexOf(":") + 1);
  const match = tail.match(/[0-9]+(?:\.[0-9]+)?/);
  return match ? Number(match[0]) : null;
}

export function parseMspt(value) {
  const clean = String(value ?? "").replace(/§./g, "");
  // Paper 1.21.x tick-time output is avg/min/max and includes a glyph before
  // the values. Do not mislabel its minimum as p95.
  const four = clean.match(/([0-9]+(?:\.[0-9]+)?)\s*\/\s*([0-9]+(?:\.[0-9]+)?)\s*\/\s*([0-9]+(?:\.[0-9]+)?)\s*\/\s*([0-9]+(?:\.[0-9]+)?)/);
  if (four) {
    return {
      avg: null,
      min: Number(four[1]),
      median: Number(four[2]),
      p95: Number(four[3]),
      max: Number(four[4])
    };
  }
  const three = clean.match(/([0-9]+(?:\.[0-9]+)?)\s*\/\s*([0-9]+(?:\.[0-9]+)?)\s*\/\s*([0-9]+(?:\.[0-9]+)?)/);
  return three ? {
    avg: Number(three[1]),
    min: Number(three[2]),
    median: null,
    p95: null,
    max: Number(three[3])
  } : null;
}


export function compareMspt(enabled, control) {
  if (!enabled || !control) return null;
  if (Number.isFinite(enabled.p95) && Number.isFinite(control.p95)) {
    return { statistic: "p95", enabled: enabled.p95, control: control.p95 };
  }
  if (Number.isFinite(enabled.avg) && Number.isFinite(control.avg)) {
    return { statistic: "average", enabled: enabled.avg, control: control.avg };
  }
  return null;
}
