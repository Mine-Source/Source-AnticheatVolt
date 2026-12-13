import { readFile, writeFile } from "node:fs/promises";

const [pluginJsonPath, pluginCsvPath, controlJsonPath, controlCsvPath, outputPath = "performance-comparison.json"] =
  process.argv.slice(2);
if (!pluginJsonPath || !pluginCsvPath || !controlJsonPath || !controlCsvPath) {
  throw new Error("Usage: node compare-control.mjs <plugin.json> <plugin.csv> <control.json> <control.csv> [output.json]");
}

const readJson = async path => JSON.parse(await readFile(path, "utf8"));
const parseCsv = async path => {
  const lines = (await readFile(path, "utf8")).trim().split(/\r?\n/);
  return lines.slice(1).map(line => {
    const [timestamp, cpu, rss] = line.split(",");
    return { timestampMs: Date.parse(timestamp), cpu: Number(cpu), rssKb: Number(rss) };
  }).filter(row => Number.isFinite(row.timestampMs) && Number.isFinite(row.cpu) && Number.isFinite(row.rssKb));
};
const mean = values => values.length ? values.reduce((sum, value) => sum + value, 0) / values.length : null;
const percentile = (values, p) => {
  if (!values.length) return null;
  const sorted = [...values].sort((a, b) => a - b);
  return sorted[Math.max(0, Math.min(sorted.length - 1, Math.ceil(p * sorted.length) - 1))];
};
const parseTps = value => {
  const source = String(value ?? "");
  const tail = source.slice(source.lastIndexOf(":") + 1);
  const match = tail.match(/[0-9]+(?:\.[0-9]+)?/);
  return match ? Number(match[0]) : null;
};
const parseMspt = value => {
  const clean = String(value ?? "").replace(/§./g, "");
  const match = clean.match(/(?:^|:)\s*([0-9]+(?:\.[0-9]+)?)\s*\/\s*([0-9]+(?:\.[0-9]+)?)\s*\/\s*([0-9]+(?:\.[0-9]+)?)\s*\/\s*([0-9]+(?:\.[0-9]+)?)/);
  if (match) {
    return {
      min: Number(match[1]),
      median: Number(match[2]),
      p95: Number(match[3]),
      max: Number(match[4])
    };
  }
  // Keep compatibility with older Paper output that exposed only three values.
  const legacy = clean.match(/(?:^|:)\s*([0-9]+(?:\.[0-9]+)?)\s*\/\s*([0-9]+(?:\.[0-9]+)?)\s*\/\s*([0-9]+(?:\.[0-9]+)?)/);
  return legacy ? { min: Number(legacy[1]), median: null, p95: Number(legacy[2]), max: Number(legacy[3]) } : null;
};
const summarizeProcess = (rows, stage) => {
  const start = Date.parse(stage.startedAtUtc);
  const end = Date.parse(stage.finishedAtUtc);
  const samples = rows.filter(row => row.timestampMs >= start && row.timestampMs <= end);
  const cpu = samples.map(row => row.cpu);
  const rss = samples.map(row => row.rssKb);
  return {
    sampleCount: samples.length,
    cpuPercentMean: mean(cpu),
    cpuPercentP95: percentile(cpu, 0.95),
    cpuPercentMax: cpu.length ? Math.max(...cpu) : null,
    rssKbMean: mean(rss),
    rssKbP95: percentile(rss, 0.95),
    rssKbMax: rss.length ? Math.max(...rss) : null
  };
};
const delta = (enabled, control) => enabled == null || control == null ? null : enabled - control;
const deltaPercent = (enabled, control) =>
  enabled == null || control == null || control === 0 ? null : ((enabled - control) / control) * 100;

const [plugin, control, pluginRows, controlRows] = await Promise.all([
  readJson(pluginJsonPath), readJson(controlJsonPath), parseCsv(pluginCsvPath), parseCsv(controlCsvPath)
]);
if (!plugin.completed || !control.completed) {
  throw new Error("Cannot compare incomplete load runs: plugin=" + plugin.completed + ", control=" + control.completed);
}

const controlByCount = new Map(control.stages.map(stage => [stage.requestedClients, stage]));
const pluginMetrics = new Map((plugin.serverMetrics ?? []).map(sample => [sample.stage, sample]));
const controlMetrics = new Map((control.metrics ?? []).map(sample => [sample.stage, sample]));
const comparisons = [];
for (const enabledStage of plugin.loadStages ?? []) {
  const baselineStage = controlByCount.get(enabledStage.requestedClients);
  if (!baselineStage) continue;
  const label = "load-" + enabledStage.requestedClients;
  const enabledMetric = pluginMetrics.get(label);
  const baselineMetric = controlMetrics.get(label);
  const enabledTps = parseTps(enabledMetric?.tps);
  const baselineTps = parseTps(baselineMetric?.tps);
  const enabledMspt = parseMspt(enabledMetric?.mspt);
  const baselineMspt = parseMspt(baselineMetric?.mspt);
  const enabledProcess = summarizeProcess(pluginRows, enabledStage);
  const baselineProcess = summarizeProcess(controlRows, baselineStage);
  if (!enabledMetric || !baselineMetric || enabledMetric.error || baselineMetric.error
      || enabledTps == null || baselineTps == null || !enabledMspt || !baselineMspt
      || enabledProcess.sampleCount === 0 || baselineProcess.sampleCount === 0) {
    throw new Error("Incomplete performance evidence for " + label);
  }
  comparisons.push({
    clients: enabledStage.requestedClients,
    pluginEnabled: {
      spawnedClients: enabledStage.spawnedClients,
      tps: enabledTps,
      msptP95: enabledMspt.p95,
      process: enabledProcess
    },
    pluginDisabled: {
      spawnedClients: baselineStage.spawnedClients,
      tps: baselineTps,
      msptP95: baselineMspt.p95,
      process: baselineProcess
    },
    delta: {
      tps: delta(enabledTps, baselineTps),
      msptP95: delta(enabledMspt.p95, baselineMspt.p95),
      cpuPercentMean: delta(enabledProcess.cpuPercentMean, baselineProcess.cpuPercentMean),
      cpuPercentMeanPercent: deltaPercent(enabledProcess.cpuPercentMean, baselineProcess.cpuPercentMean),
      rssKbMean: delta(enabledProcess.rssKbMean, baselineProcess.rssKbMean),
      rssKbMeanPercent: deltaPercent(enabledProcess.rssKbMean, baselineProcess.rssKbMean)
    }
  });
}
if (!comparisons.length) throw new Error("No matching client-count stages were available for comparison");

const report = {
  schema: "source-anticheatvolt-performance-comparison/v1",
  kind: "synthetic-same-runner-class-comparison",
  limitation: "Paper process metrics are interval CPU/RSS samples. Jobs use the same GitHub-hosted runner class, not the same physical host; results are CI-relative and not production capacity claims.",
  pluginRun: { startedAt: plugin.startedAt, finishedAt: plugin.finishedAt },
  controlRun: { startedAt: control.startedAt, finishedAt: control.finishedAt },
  comparisons
};
await writeFile(outputPath, JSON.stringify(report, null, 2) + "\n");
const csv = [
  "clients,plugin_tps,control_tps,tps_delta,plugin_mspt_p95,control_mspt_p95,mspt_p95_delta,plugin_cpu_mean,control_cpu_mean,cpu_delta,cpu_delta_percent,plugin_rss_mean_kb,control_rss_mean_kb,rss_delta_kb,rss_delta_percent",
  ...comparisons.map(row => [
    row.clients,
    row.pluginEnabled.tps,
    row.pluginDisabled.tps,
    row.delta.tps,
    row.pluginEnabled.msptP95,
    row.pluginDisabled.msptP95,
    row.delta.msptP95,
    row.pluginEnabled.process.cpuPercentMean,
    row.pluginDisabled.process.cpuPercentMean,
    row.delta.cpuPercentMean,
    row.delta.cpuPercentMeanPercent ?? "",
    row.pluginEnabled.process.rssKbMean,
    row.pluginDisabled.process.rssKbMean,
    row.delta.rssKbMean,
    row.delta.rssKbMeanPercent ?? ""
  ].join(","))
].join("\n") + "\n";
await writeFile(outputPath.replace(/\.json$/i, ".csv"), csv);
console.log(JSON.stringify(report, null, 2));
