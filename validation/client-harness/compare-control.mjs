import { compareMspt, parseMspt, parseTps } from "./metrics.mjs";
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
  const msptComparison = compareMspt(enabledMspt, baselineMspt);
  const enabledProcess = summarizeProcess(pluginRows, enabledStage);
  const baselineProcess = summarizeProcess(controlRows, baselineStage);
  const enabledDurationMs = Date.parse(enabledStage.finishedAtUtc) - Date.parse(enabledStage.startedAtUtc);
  const baselineDurationMs = Date.parse(baselineStage.finishedAtUtc) - Date.parse(baselineStage.startedAtUtc);
  const durationRatio = Math.max(enabledDurationMs, baselineDurationMs) / Math.max(1, Math.min(enabledDurationMs, baselineDurationMs));
  if (enabledStage.spawnedClients !== enabledStage.requestedClients
      || baselineStage.spawnedClients !== baselineStage.requestedClients
      || enabledStage.spawnedClients !== baselineStage.spawnedClients
      || !Number.isFinite(enabledDurationMs) || !Number.isFinite(baselineDurationMs)
      || durationRatio > 1.25
      || !enabledMetric || !baselineMetric || enabledMetric.error || baselineMetric.error
      || enabledTps == null || baselineTps == null || !enabledMspt || !baselineMspt
      || !msptComparison
      || enabledProcess.sampleCount < 5 || baselineProcess.sampleCount < 5) {
    throw new Error("Incomplete or mismatched performance evidence for " + label
      + " (clients " + enabledStage.spawnedClients + "/" + baselineStage.spawnedClients
      + ", duration ratio " + durationRatio.toFixed(2)
      + ", samples " + enabledProcess.sampleCount + "/" + baselineProcess.sampleCount + ")");
  }
  comparisons.push({
    clients: enabledStage.requestedClients,
    workload: {
      pluginDurationMs: enabledDurationMs,
      controlDurationMs: baselineDurationMs,
      durationRatio,
      pluginMetricSamples: enabledProcess.sampleCount,
      controlMetricSamples: baselineProcess.sampleCount
    },
    pluginEnabled: {
      spawnedClients: enabledStage.spawnedClients,
      tps: enabledTps,
      msptAverage: enabledMspt.avg,
      msptP95: enabledMspt.p95,
      msptComparisonValue: msptComparison.enabled,
      process: enabledProcess
    },
    pluginDisabled: {
      spawnedClients: baselineStage.spawnedClients,
      tps: baselineTps,
      msptAverage: baselineMspt.avg,
      msptP95: baselineMspt.p95,
      msptComparisonValue: msptComparison.control,
      process: baselineProcess
    },
    delta: {
      tps: delta(enabledTps, baselineTps),
      msptStatistic: msptComparison.statistic,
      msptComparisonValue: delta(msptComparison.enabled, msptComparison.control),
      msptAverage: delta(enabledMspt.avg, baselineMspt.avg),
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
  "clients,plugin_tps,control_tps,tps_delta,mspt_statistic,plugin_mspt_value,control_mspt_value,mspt_delta,plugin_mspt_avg,control_mspt_avg,mspt_avg_delta,plugin_cpu_mean,control_cpu_mean,cpu_delta,cpu_delta_percent,plugin_rss_mean_kb,control_rss_mean_kb,rss_delta_kb,rss_delta_percent",
  ...comparisons.map(row => [
    row.clients,
    row.pluginEnabled.tps,
    row.pluginDisabled.tps,
    row.delta.tps,
    row.delta.msptStatistic,
    row.pluginEnabled.msptComparisonValue,
    row.pluginDisabled.msptComparisonValue,
    row.delta.msptComparisonValue,
    row.pluginEnabled.msptAverage,
    row.pluginDisabled.msptAverage,
    row.delta.msptAverage,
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
