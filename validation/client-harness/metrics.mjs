export function parseTps(value) {
  const source = String(value ?? "");
  const tail = source.slice(source.lastIndexOf(":") + 1);
  const match = tail.match(/[0-9]+(?:\\.[0-9]+)?/);
  return match ? Number(match[0]) : null;
}

export function parseMspt(value) {
  const clean = String(value ?? "").replace(/§./g, "");
  // Paper 1.21.x prefixes its first numeric triplet with a glyph after the
  // label colon; match the first numeric sequence instead of anchoring to ':'.
  const four = clean.match(/([0-9]+(?:\\.[0-9]+)?)\\s*\\/\\s*([0-9]+(?:\\.[0-9]+)?)\\s*\\/\\s*([0-9]+(?:\\.[0-9]+)?)\\s*\\/\\s*([0-9]+(?:\\.[0-9]+)?)/);
  if (four) {
    return {
      min: Number(four[1]),
      median: Number(four[2]),
      p95: Number(four[3]),
      max: Number(four[4])
    };
  }
  // Older Paper versions exposed only three values; treat the middle value as
  // the best available tail-latency proxy and preserve the raw source in CI.
  const legacy = clean.match(/([0-9]+(?:\\.[0-9]+)?)\\s*\\/\\s*([0-9]+(?:\\.[0-9]+)?)\\s*\\/\\s*([0-9]+(?:\\.[0-9]+)?)/);
  return legacy ? {
    min: Number(legacy[1]),
    median: null,
    p95: Number(legacy[2]),
    max: Number(legacy[3])
  } : null;
}
