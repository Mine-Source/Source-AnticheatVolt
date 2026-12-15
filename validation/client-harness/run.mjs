import mineflayer from "mineflayer";
import { Rcon } from "rcon-client";
import { readFile, readdir, writeFile } from "node:fs/promises";
import { resolve } from "node:path";

const host = process.env.MC_HOST ?? "127.0.0.1";
const port = Number(process.env.MC_PORT ?? "25577");
const rconPort = Number(process.env.RCON_PORT ?? "25575");
const rconPassword = process.env.RCON_PASSWORD ?? "volt-ci-only";
const timeoutMs = 30_000;
const results = {
  schema: "source-anticheatvolt-client-run/v1",
  kind: "synthetic",
  host,
  port,
  startedAt: new Date().toISOString(),
  clients: [],
  loadStages: [],
  serverMetrics: [],
  worldSetup: null,
  movementTraceExports: [],
  movementResiduals: [],
  worldJournal: [],
  entityJournal: [],
  violationReviews: [],
  failures: []
};

const sleep = ms => new Promise(resolve => setTimeout(resolve, ms));

function withTimeout(promise, ms, label) {
  let timer;
  return Promise.race([
    promise,
    new Promise((_, reject) => { timer = setTimeout(() => reject(new Error(label + " timed out after " + ms + "ms")), ms); })
  ]).finally(() => clearTimeout(timer));
}

function connect(username, label) {
  return new Promise((resolve, reject) => {
    const bot = mineflayer.createBot({
      host, port, username, auth: "offline", version: false,
      hideErrors: false
    });
    const record = { username, label, connected: false, spawned: false, packetsSent: 0, disconnectReason: null, messages: [] };
    const timer = setTimeout(() => {
      bot.quit("validation timeout");
      reject(new Error(label + " did not spawn within " + timeoutMs + "ms"));
    }, timeoutMs);
    bot.once("login", () => { record.connected = true; });
    bot.once("spawn", () => {
      clearTimeout(timer);
      record.spawned = true;
      resolve({ bot, record });
    });
    bot.on("kicked", reason => { record.disconnectReason = String(reason); if (!record.spawned) { clearTimeout(timer); reject(new Error(label + " kicked before spawn: " + record.disconnectReason)); } });
    bot.on("end", reason => { record.disconnectReason ??= String(reason ?? "connection ended"); if (!record.spawned) { clearTimeout(timer); reject(new Error(label + " ended before spawn: " + record.disconnectReason)); } });
    bot.on("messagestr", message => { record.messages.push(String(message)); });
    bot.on("error", error => { record.error = String(error); });
  });
}

async function sampleServerMetrics(stage) {
  let rcon;
  const sample = { stage, capturedAt: new Date().toISOString(), tps: null, mspt: null, error: null };
  try {
    rcon = await withTimeout(Rcon.connect({ host: "127.0.0.1", port: rconPort, password: rconPassword }), 5_000, "RCON connect");
    sample.tps = await withTimeout(rcon.send("tps"), 5_000, "RCON TPS query");
    sample.mspt = await withTimeout(rcon.send("mspt"), 5_000, "RCON MSPT query");
  } catch (error) {
    sample.error = String(error?.message ?? error);
  } finally {
    try { await rcon?.end(); } catch {}
  }
  results.serverMetrics.push(sample);
}

async function sendServerCommand(command) {
  const rcon = await withTimeout(Rcon.connect({ host: "127.0.0.1", port: rconPort, password: rconPassword }), 5_000, "RCON connect");
  try {
    return await withTimeout(rcon.send(command), 5_000, "RCON command " + command);
  } finally {
    await rcon.end();
  }
}

async function exportMovementTrace(client, requireSamples = false) {
  if (client.record.disconnectReason) {
    results.movementTraceExports.push({
      username: client.record.username,
      exported: false,
      disconnected: true,
      sampleCount: 0,
      message: client.record.disconnectReason
    });
    if (requireSamples) throw new Error("Legitimate client disconnected before movement trace export");
    return;
  }
  const output = String(await sendServerCommand("volt debug movement " + client.record.username + " export"));
  const message = output.split(/\r?\n/).find(value => value.includes("Movement trace exported")) ?? null;
  const sampleMatch = message?.match(/\((\d+) samples\)/);
  const sampleCount = sampleMatch ? Number(sampleMatch[1]) : 0;
  results.movementTraceExports.push({
    username: client.record.username,
    exported: Boolean(message),
    disconnected: Boolean(client.record.disconnectReason),
    sampleCount,
    message: message ?? output,
    consoleOutput: output
  });
  if (!message || (requireSamples && sampleCount === 0)) {
    throw new Error("Movement trace export did not contain usable samples for " + client.record.username + ": " + output);
  }
}

async function queryWorldJournal(client, label, x, y, z, visibleToken, journalToken) {
  let output = "";
  let result = null;
  let visibleMatched = false;
  let journalMatched = false;
  // Packet delivery and the server-side MONITOR journal are asynchronous
  // relative to Mineflayer's dig/place promise. Poll briefly so this assertion
  // tests the eventual per-viewer state rather than a same-tick race.
  for (let attempt = 0; attempt < 30; attempt++) {
    output = String(await sendServerCommand("volt debug world " + client.record.username
      + " " + x + " " + y + " " + z));
    const visible = output.split(/\r?\n/).find(message => message.includes("Viewer block state")) ?? null;
    const journal = output.split(/\r?\n/).find(message => message.includes("Server mutation journal")) ?? null;
    const statePrefix = visible?.split(" | stateId=")[0] ?? null;
    const viewerState = statePrefix?.split(":").slice(1).join(":").trim() ?? null;
    const stateIdMatch = visible?.match(/\\| stateId=([^|]+)/);
    const viewerStateId = stateIdMatch?.[1]?.trim() ?? "UNKNOWN";
    const viewerSnapshotKnown = Boolean(viewerState && viewerState !== "UNKNOWN" && viewerStateId !== "UNKNOWN");
    visibleMatched = viewerSnapshotKnown
      && viewerState.toLowerCase().includes(visibleToken.toLowerCase());
    // A material-only substring is not enough: water levels, piston-head type,
    // facing, open/powered state and other BlockData properties affect physics.
    // The viewer's decoded state must exactly match the journal's committed
    // AFTER state for this coordinate.
    // Match the committed AFTER state only. Searching the whole transition
    // lets an old value in the before-state falsely satisfy a retraction
    // assertion (for example, extended=false -> extended=true).
    const journalTransition = journal?.split("Server mutation journal:").pop()
      ?.split(" at ")[0] ?? "";
    const journalStates = journalTransition.split(" -> ");
    const journalAfterState = journalStates.length > 1
      ? journalStates.slice(1).join(" -> ")
      : "";
    const viewerJournalStateMatched = Boolean(viewerState && journalAfterState
      && viewerState.toLowerCase() === journalAfterState.toLowerCase());
    journalMatched = Boolean(journal && !journal.toLowerCase().includes("no retained event")
      && journalAfterState.toLowerCase().includes(journalToken.toLowerCase()));
    result = {
      label, x, y, z, visible, journal, journalAfterState, viewerState, viewerStateId, viewerSnapshotKnown,
      viewerSnapshotMatched: viewerSnapshotKnown ? visibleMatched : null,
      viewerJournalStateMatched,
      consoleOutput: output,
      pollAttempts: attempt + 1
    };
    if (visibleMatched && journalMatched && viewerJournalStateMatched) break;
    await sleep(100);
  }
  results.worldJournal.push(result);
  // UNKNOWN remains fail-closed: retrying does not turn missing coverage into
  // evidence. A known but stale viewer state is a real replication mismatch.
  if (!result?.viewerSnapshotKnown || !visibleMatched || !result.viewerJournalStateMatched) {
    throw new Error("Per-viewer block snapshot mismatch for " + label
      + " (viewer state must exactly equal journal after-state): " + output);
  }
  if (!journalMatched) {
    throw new Error("Server mutation journal mismatch for " + label + ": " + output);
  }
  return result;
}
async function queryEntityJournal(client, label, entityId, expectedRemoved, expectedX = null) {
  const output = String(await sendServerCommand("volt debug entity " + client.record.username + " " + entityId));
  const line = output.split(/\r?\n/).find(message => message.includes("Viewer entity " + entityId + ":")) ?? null;
  const result = { label, entityId, expectedRemoved, expectedX, line, consoleOutput: output };
  results.entityJournal.push(result);
  if (!line || !line.includes("removed=" + expectedRemoved)) {
    throw new Error("Per-viewer entity journal mismatch for " + label + ": " + output);
  }
  if (expectedX != null) {
    const match = line.match(/ at (-?[0-9]+(?:[.][0-9]+)?),(-?[0-9]+(?:[.][0-9]+)?),(-?[0-9]+(?:[.][0-9]+)?)/);
    if (!match || Math.abs(Number(match[1]) - expectedX) > 0.01) {
      throw new Error("Entity teleport was not retained for " + label + ": " + output);
    }
  }
}

async function captureViolationReview(client) {
  let output = "";
  if (!client.record.disconnectReason) {
    output = String(await sendServerCommand("volt debug violations " + client.record.username));
  }
  const messages = output.split(/\r?\n/).filter(Boolean);
  const violationLines = messages.filter(message => /\bVL\s+[0-9]/.test(message));
  const violationCount = violationLines.reduce((total, message) => {
    const match = message.match(/\bevidence\s+(\d+)/i);
    return total + (match ? Number(match[1]) : 0);
  }, 0);
  const review = {
    username: client.record.username,
    label: client.record.label,
    violationCount,
    violationLines,
    hasEvidence: violationCount > 0,
    noRetainedEvidence: messages.some(message => message.includes("No retained evidence")),
    messages,
    consoleOutput: output
  };
  results.violationReviews.push(review);
  // The labelled legitimate corpus is a hard false-positive gate, not just
  // diagnostic output. A single retained violation must fail this scenario.
  if (client.record.label.startsWith("legitimate") && violationCount > 0) {
    throw new Error("Legitimate client produced retained cheat evidence: " + JSON.stringify(review));
  }
}

async function driveWithInput(bot, flags, durationMs) {
  const ticks = Math.max(1, Math.ceil(durationMs / 50));
  for (let tick = 0; tick < ticks; tick++) {
    // 1.21.11 carries player controls in ServerboundPlayerInputPacket.
    // Explicitly send it because protocol bots may simulate position locally
    // without emitting the same input stream as the vanilla client.
    bot._client.write("player_input", {
      inputs: {
        forward: Boolean(flags.forward),
        backward: Boolean(flags.backward),
        left: Boolean(flags.left),
        right: Boolean(flags.right),
        jump: Boolean(flags.jump),
        shift: Boolean(flags.shift),
        sprint: Boolean(flags.sprint)
      }
    });
    await sleep(50);
  }
}

async function collectMovementResiduals() {
  const traceDirectory = process.env.MOVEMENT_TRACE_DIR ?? resolve(process.cwd(), "../../runtime/plugins/SourceAnticheatVolt/movement-traces");
  const files = await readdir(traceDirectory);
  const summarize = values => {
    const sorted = values.filter(Number.isFinite).sort((a, b) => a - b);
    return {
      sampleCount: sorted.length,
      mean: sorted.length ? sorted.reduce((sum, value) => sum + value, 0) / sorted.length : null,
      p95: sorted.length ? sorted[Math.min(sorted.length - 1, Math.ceil(sorted.length * 0.95) - 1)] : null,
      max: sorted.length ? sorted[sorted.length - 1] : null
    };
  };
  for (const file of files.filter(name => name.endsWith(".csv"))) {
    const rows = (await readFile(resolve(traceDirectory, file), "utf8")).trim().split(/\r?\n/);
    const samples = rows.slice(1).map(row => {
      const columns = row.split(",");
      return {
        residual: Number(columns[9]),
        forward: Number(columns[11]),
        strafe: Number(columns[12]),
        onGround: columns[13] === "true",
        inWater: columns[14] === "true",
        climbing: columns[15] === "true",
        sprinting: columns[16] === "true",
        sneaking: columns[17] === "true",
        jumping: columns[18] === "true"
      };
    }).filter(sample => Number.isFinite(sample.residual));
    const groups = {
      grounded: samples.filter(sample => sample.onGround),
      airborne: samples.filter(sample => !sample.onGround),
      inWater: samples.filter(sample => sample.inWater),
      climbing: samples.filter(sample => sample.climbing),
      sprinting: samples.filter(sample => sample.sprinting),
      sneaking: samples.filter(sample => sample.sneaking),
      jumping: samples.filter(sample => sample.jumping),
      forwardInput: samples.filter(sample => sample.forward > 0),
      strafeInput: samples.filter(sample => Math.abs(sample.strafe) > 0)
    };
    results.movementResiduals.push({
      file,
      ...summarize(samples.map(sample => sample.residual)),
      groups: Object.fromEntries(Object.entries(groups).map(([name, group]) =>
        [name, summarize(group.map(sample => sample.residual))]))
    });
  }
}

async function runMovementOnly(legit) {
  await sendServerCommand("op VoltLegitBot");
  await sendServerCommand("gamemode survival VoltLegitBot");
  await sendServerCommand("tp VoltLegitBot 0.5 64 0.5");
  await legit.bot.waitForChunksToLoad();
  await sleep(500);
  const apply = async (flags, durationMs) => {
    const controls = {
      forward: "forward", backward: "back", left: "left", right: "right",
      jump: "jump", shift: "sneak", sprint: "sprint"
    };
    for (const [flag, control] of Object.entries(controls)) {
      legit.bot.setControlState(control, Boolean(flags[flag]));
    }
    await driveWithInput(legit.bot, flags, durationMs);
  };

  console.log("[movement] collecting walk, sprint, jump, diagonal and sneak traces");
  await apply({ forward: true }, 1_000);
  await apply({ forward: true, sprint: true }, 1_000);
  await apply({ forward: true, sprint: true, jump: true }, 250);
  await apply({ forward: true, sprint: true }, 750);
  await apply({ forward: true, right: true }, 1_000);
  await apply({ forward: true, shift: true }, 1_000);
  await apply({}, 250);

  console.log("[movement] validating live speed and slowness attributes");
  await sendServerCommand("effect give VoltLegitBot minecraft:speed 10 0 true");
  await apply({ forward: true }, 750);
  await sendServerCommand("effect clear VoltLegitBot minecraft:speed");
  await sendServerCommand("effect give VoltLegitBot minecraft:slowness 10 0 true");
  await apply({ forward: true }, 750);
  await sendServerCommand("effect clear VoltLegitBot minecraft:slowness");
  await sendServerCommand("effect give VoltLegitBot minecraft:jump_boost 10 0 true");
  await apply({ forward: true, jump: true }, 250);
  await apply({ forward: true }, 750);
  await sendServerCommand("effect clear VoltLegitBot minecraft:jump_boost");
  await apply({}, 250);

  await exportMovementTrace(legit, true);
  await captureViolationReview(legit);

  console.log("[movement] connecting adversarial movement client");
  adversarial = await connect("VoltModifiedBot", "adversarial");
  results.clients.push(adversarial.record);
  await sendServerCommand("op VoltModifiedBot");
  await sendServerCommand("gamemode survival VoltModifiedBot");
  await sendServerCommand("tp VoltModifiedBot 0.5 65.5 0.5");
  await sleep(500);
  const start = adversarial.bot.entity.position.clone();
  for (let index = 1; index <= 40; index++) {
    adversarial.bot._client.write("position", {
      x: start.x + index * 0.6,
      y: start.y,
      z: start.z,
      flags: { onGround: false, hasHorizontalCollision: false }
    });
    adversarial.record.packetsSent++;
    await sleep(50);
  }
  await sleep(1_000);
  await exportMovementTrace(adversarial, true);
  await captureViolationReview(adversarial);
  await collectMovementResiduals();

  const legitimateResidual = results.movementResiduals.find(item => item.file.startsWith("VoltLegitBot-"));
  const modifiedResidual = results.movementResiduals.find(item => item.file.startsWith("VoltModifiedBot-"));
  if (!legitimateResidual || legitimateResidual.sampleCount < 20) {
    throw new Error("Legitimate movement calibration trace is missing or too short: " + JSON.stringify(legitimateResidual));
  }
  if (!modifiedResidual || modifiedResidual.sampleCount < 8) {
    throw new Error("Modified movement calibration trace is missing or too short: " + JSON.stringify(modifiedResidual));
  }
  if (modifiedResidual.p95 <= legitimateResidual.p95 + 0.15) {
    throw new Error("Modified movement telemetry did not separate from the legitimate baseline: "
      + JSON.stringify({ legitimate: legitimateResidual, modified: modifiedResidual }));
  }
  results.movementCalibrationComparison = {
    mode: "shadow-telemetry-only",
    detectionClaimed: false,
    legitimateP95: legitimateResidual.p95,
    modifiedP95: modifiedResidual.p95,
    separation: modifiedResidual.p95 - legitimateResidual.p95,
    legitimateGroups: legitimateResidual.groups,
    passed: true
  };
  results.legitimateSequence = "walk-sprint-jump-diagonal-sneak-speed-slowness-jumpboost";
  results.adversarialSequence = "40 position packets with 0.6-block horizontal increments";
}

async function runLoadStage(count) {
  const startedAt = Date.now();
  const clients = [];
  const failures = [];
  // Paper and Velocity throttle repeated logins from one source address.
  // Pace this synthetic same-IP lane; all clients remain active together
  // after they have spawned, so the movement load is still concurrent.
  await sleep(4_250);
  for (let index = 0; index < count; index++) {
    try {
      clients.push(await connect(
        "VoltLoad" + String(index).padStart(3, "0"), "legitimate-load"
      ));
    } catch (error) {
      failures.push(String(error));
    }
    if (index + 1 < count) await sleep(4_250);
  }
  for (let index = 0; index < clients.length; index++) {
    const bot = clients[index].bot;
    // Mineflayer emits both POSITION and POSITION_LOOK for the same simulated
    // tick. Vanilla sends one movement packet per tick; retain POSITION_LOOK
    // only so the Timer check sees a realistic 20-packet/second client.
    const originalWrite = bot._client.write.bind(bot._client);
    bot._client.write = (name, params) => {
      if (name === "position") return;
      return originalWrite(name, params);
    };
    bot.setControlState("forward", true);
    if (index % 2 === 0) bot.setControlState("sprint", true);
  }
  try {
    if (count >= 20) await writeFile("load-stage-20-active", new Date().toISOString());
    await sleep(8_000);
    // Review every synthetic legitimate load client, not only the single
    // hand-driven baseline. Any retained movement evidence is a false-positive
    // candidate and must fail this CI lane.
    for (const client of clients) await captureViolationReview(client);
  } finally {
    // Always release sockets even when a false-positive assertion fails.
    for (const client of clients) {
      client.bot.clearControlStates();
      try { client.bot.quit("load stage complete"); } catch {}
    }
  }
  await sampleServerMetrics("load-" + count);
  const finishedAt = Date.now();
  const stage = {
    requestedClients: count,
    spawnedClients: clients.length,
    failedClients: failures.length,
    failures,
    startedAtUtc: new Date(startedAt).toISOString(),
    finishedAtUtc: new Date(finishedAt).toISOString(),
    durationMs: finishedAt - startedAt,
    sampledPositions: clients.slice(0, 10).map(client => ({
      username: client.record.username,
      position: client.bot.entity?.position?.toArray?.() ?? null
    }))
  };
  results.loadStages.push(stage);
  await sleep(750);
  if (clients.length !== count) {
    throw new Error("Load stage " + count + " spawned " + clients.length + "/" + count + " clients");
  }
}

let legit;
let observer;
let adversarial;
try {
  // Keep the synthetic world deterministic: no hostile mobs may kill or obstruct clients.
  await sendServerCommand("difficulty peaceful");
  await sendServerCommand("gamerule doMobSpawning false");
  await sendServerCommand("gamerule spawnRadius 0");
  await sendServerCommand("setworldspawn 0 64 0");
  const padBuilder = await connect("VoltPadBuilder", "setup");
  results.clients.push(padBuilder.record);
  // The bot may spawn in a chunk outside the deterministic arena. Teleport
  // into the arena first, then wait for its chunk data before issuing fills.
  await sendServerCommand("tp VoltPadBuilder 0.5 64 0.5");
  await padBuilder.bot.waitForChunksToLoad();
  // Keep the pad inside the chunks loaded around the setup player. Large fills
  // into unloaded chunks silently fail with "That position is not loaded".
  const floorFill = await sendServerCommand("fill -40 63 -40 40 63 40 minecraft:stone");
  const airFills = [];
  for (let y = 64; y <= 69; y++) {
    airFills.push(await sendServerCommand("fill -40 " + y + " -40 40 " + y + " 40 minecraft:air"));
  }
  // Verify the authoritative client-side chunk snapshot instead of relying
  // on chat delivery: RCON "say" output can be absent from Mineflayer's message
  // stream even when the conditional command succeeds.
  const setupVec = padBuilder.bot.entity.position.constructor;
  const floorPosition = new setupVec(0, 63, 0);
  const airPosition = new setupVec(0, 64, 0);
  let floorBlock = null;
  let airBlock = null;
  for (let attempt = 0; attempt < 20; attempt++) {
    floorBlock = padBuilder.bot.blockAt(floorPosition);
    airBlock = padBuilder.bot.blockAt(airPosition);
    if (floorBlock?.name === "stone" && airBlock?.name === "air") break;
    await sleep(100);
  }
  const floorVerified = floorBlock?.name === "stone";
  const airVerified = airBlock?.name === "air";
  results.worldSetup = {
    floorFill,
    airFills,
    floorVerified,
    airVerified,
    observedFloorBlock: floorBlock?.name ?? null,
    observedAirBlock: airBlock?.name ?? null
  };
  if (!floorVerified || !airVerified) {
    throw new Error("Deterministic spawn pad was not prepared: " + JSON.stringify(results.worldSetup));
  }
  await sendServerCommand("tp VoltPadBuilder 0.5 64 0.5");
  padBuilder.bot.quit("pad setup complete");
  await sleep(500);
  if (!padBuilder.record.disconnectReason) throw new Error("Temporary pad builder did not disconnect before baseline sampling");
  console.log("[harness] collecting baseline server metrics");
  await sampleServerMetrics("baseline-no-clients");
  await sendServerCommand("op VoltLegitBot");
  await sendServerCommand("op VoltModifiedBot");

  console.log("[harness] connecting legitimate client");
  legit = await connect("VoltLegitBot", "legitimate");
  results.clients.push(legit.record);
  await sendServerCommand("gamemode survival VoltLegitBot");
  await sleep(500);

  await sendServerCommand("tp VoltLegitBot 0.5 64 0.5");
  await legit.bot.waitForChunksToLoad();
  await sleep(500);

  if (process.env.MOVEMENT_ONLY === "true") {
    await runMovementOnly(legit);
  } else {
  // A separate observer avoids confusing the actor client's local block prediction
  // with server-delivered block updates. The observer must receive the committed
  // mutation over the network before its per-viewer snapshot is queried.
  // Velocity defaults to a 3-second login rate limit per source address.
  await sleep(4_000);
  observer = await connect("VoltObserver", "observer");
  results.clients.push(observer.record);
  await sendServerCommand("tp VoltObserver 0.5 64 0.5");
  await observer.bot.waitForChunksToLoad();
  await sleep(500);
  const base = { x: 0, y: 64, z: 0 };
  const spawnPosition = legit.bot.entity.position;
  if (Math.abs(spawnPosition.x - 0.5) > 0.2 || Math.abs(spawnPosition.y - 64) > 0.2
      || Math.abs(spawnPosition.z - 0.5) > 0.2) {
    throw new Error("Legitimate client did not reach deterministic test pad: " + JSON.stringify(spawnPosition));
  }

  // Exercise real Bukkit block break/place event paths on the disposable world.
  const Vec3 = legit.bot.entity.position.constructor;
  await sendServerCommand("setblock " + (base.x + 1) + " " + base.y + " " + base.z + " minecraft:dirt");
  const supportX = base.x - 1;
  const supportY = base.y - 1;
  const supportZ = base.z;
  // Clear both the support block and its placement cell: spawn may be under
  // foliage, and Mineflayer correctly refuses to replace occupied leaves.
  await sendServerCommand("setblock " + supportX + " " + supportY + " " + supportZ + " minecraft:stone");
  // Clear the entire placement column so gravity blocks cannot fall back into
  // the target between the RCON edit and the client's block-state check.
  await sendServerCommand("fill " + supportX + " " + (supportY + 1) + " " + supportZ
    + " " + supportX + " " + (supportY + 7) + " " + supportZ + " minecraft:air");
  await sendServerCommand("setblock " + (base.x + 1) + " " + (base.y - 1) + " " + base.z + " minecraft:stone");
  await sleep(750);
  const digTarget = legit.bot.blockAt(new Vec3(base.x + 1, base.y, base.z));
  if (!digTarget || digTarget.name !== "dirt") throw new Error("Could not prepare block-break fixture");
  console.log("[harness] breaking fixture block");
  await withTimeout(legit.bot.dig(digTarget), 10_000, "legitimate block break");
  await queryWorldJournal(observer, "player-block-break", base.x + 1, base.y, base.z, "minecraft:air", "minecraft:air");
  results.worldActions = { blockBreak: true, blockPlace: false };
  await sendServerCommand("give VoltLegitBot minecraft:stone 16");
  await sleep(500);
  const stoneItem = legit.bot.inventory.items().find(item => item.name === "stone");
  const placementReference = legit.bot.blockAt(new Vec3(supportX, supportY, supportZ));
  let placementCell = null;
  for (let attempt = 0; attempt < 30; attempt++) {
    placementCell = legit.bot.blockAt(new Vec3(supportX, supportY + 1, supportZ));
    if (placementCell?.name === "air") break;
    await sendServerCommand("setblock " + supportX + " " + (supportY + 1) + " " + supportZ + " minecraft:air");
    await sleep(100);
  }
  if (!stoneItem || !placementReference || placementReference.name !== "stone"
      || !placementCell || placementCell.name !== "air") {
    throw new Error("Could not prepare block-place fixture: support="
      + (placementReference?.name ?? "missing") + ", target=" + (placementCell?.name ?? "missing"));
  }
  await legit.bot.equip(stoneItem, "hand");
  await legit.bot.lookAt(new Vec3(supportX + 0.5, supportY + 1.0, supportZ + 0.5), true);
  await sleep(150);
  console.log("[harness] placing fixture block");
  let placementClientError = null;
  try {
    await withTimeout(legit.bot.placeBlock(placementReference, new Vec3(0, 1, 0)), 10_000, "legitimate block place");
  } catch (error) {
    // Mineflayer can miss a block-update acknowledgement even when the server
    // accepted the interaction. Verify the authoritative world before failing.
    placementClientError = String(error?.message ?? error);
  }
  await sleep(250);
  const placedBlock = legit.bot.blockAt(new Vec3(supportX, supportY + 1, supportZ));
  results.worldActions.blockPlaceVerification = {
    clientAcknowledged: placementClientError === null,
    observedBlock: placedBlock?.name ?? null,
    clientError: placementClientError
  };
  if (!placedBlock || placedBlock.name !== "stone") {
    throw new Error("Player block placement was not observed in the client world state"
      + (placementClientError ? ": " + placementClientError : ""));
  }
  results.worldActions.blockPlace = true;
  results.worldActions.blockPlaceClientAcknowledged = placementClientError === null;
  await queryWorldJournal(observer, "player-block-place", supportX, supportY + 1, supportZ,
    "minecraft:stone", "minecraft:stone");

  // Exercise actual player bucket empty/fill events, not only server-side fluid commands.
  const bucketX = base.x + 2;
  const bucketY = base.y;
  const bucketZ = base.z + 1;
  // Rebuild the bucket target column so falling terrain cannot occupy the
  // placement cell between setup and the scripted player's interaction.
  await sendServerCommand("setblock " + bucketX + " " + (bucketY - 1) + " " + bucketZ + " minecraft:stone");
  await sendServerCommand("fill " + bucketX + " " + bucketY + " " + bucketZ
    + " " + bucketX + " " + (bucketY + 7) + " " + bucketZ + " minecraft:air");
  await sleep(250);
  await legit.bot.waitForChunksToLoad();
  const bucketSupport = legit.bot.blockAt(new Vec3(bucketX, bucketY - 1, bucketZ));
  if (!bucketSupport || bucketSupport.name !== "stone") throw new Error("Bucket fixture has no solid support");
  await sendServerCommand("give VoltLegitBot minecraft:water_bucket 1");
  await sleep(300);
  const waterBucket = legit.bot.inventory.items().find(item => item.name === "water_bucket");
  if (!waterBucket) throw new Error("Water bucket was not delivered to the scripted player");
  await legit.bot.equip(waterBucket, "hand");
  await sleep(300);
  const equippedWaterBucket = legit.bot.heldItem?.name === "water_bucket";
  const selectedItemBeforeUse = String(await sendServerCommand("data get entity VoltLegitBot SelectedItem"));
  await legit.bot.lookAt(new Vec3(bucketX + 0.5, bucketY + 0.5, bucketZ + 0.5), true);
  await sleep(150);
  // Buckets are item-use actions against the ray-traced target, not generic
  // block activations. Mineflayer's activateItem emits the correct use packet.
  await legit.bot.activateItem();
  await sleep(600);
  let emptyBucket = legit.bot.inventory.items().find(item => item.name === "bucket");
  let waterSource = legit.bot.blockAt(new Vec3(bucketX, bucketY, bucketZ));
  const firstAttempt = {
    heldItem: legit.bot.heldItem?.name ?? null,
    emptyBucketCount: legit.bot.inventory.items().filter(item => item.name === "bucket").reduce((sum, item) => sum + item.count, 0),
    waterBucketCount: legit.bot.inventory.items().filter(item => item.name === "water_bucket").reduce((sum, item) => sum + item.count, 0),
    observedBlock: waterSource?.name ?? null
  };
  if ((!emptyBucket || !waterSource || waterSource.name !== "water") && legit.bot.inventory.items().some(item => item.name === "water_bucket")) {
    await sendServerCommand("tp VoltLegitBot " + (bucketX + 0.5) + " " + bucketY + " " + (bucketZ - 0.5));
    await legit.bot.waitForChunksToLoad();
    await sleep(300);
    const remainingWaterBucket = legit.bot.inventory.items().find(item => item.name === "water_bucket");
    if (remainingWaterBucket) {
      await legit.bot.equip(remainingWaterBucket, "hand");
      await legit.bot.lookAt(new Vec3(bucketX + 0.5, bucketY + 0.5, bucketZ + 0.5), true);
      await sleep(150);
      await legit.bot.activateItem();
      await sleep(700);
      emptyBucket = legit.bot.inventory.items().find(item => item.name === "bucket");
      waterSource = legit.bot.blockAt(new Vec3(bucketX, bucketY, bucketZ));
    }
  }
  results.worldActions.bucketEmptyAttempt = {
    equippedWaterBucket,
    selectedItemBeforeUse,
    firstAttempt,
    heldItem: legit.bot.heldItem?.name ?? null,
    emptyBucketCount: legit.bot.inventory.items().filter(item => item.name === "bucket").reduce((sum, item) => sum + item.count, 0),
    waterBucketCount: legit.bot.inventory.items().filter(item => item.name === "water_bucket").reduce((sum, item) => sum + item.count, 0),
    observedBlock: waterSource?.name ?? null,
    supportBlock: bucketSupport.name,
    playerPosition: legit.bot.entity.position.toString()
  };
  if (!equippedWaterBucket || !emptyBucket || !waterSource || waterSource.name !== "water") {
    throw new Error("Water bucket placement did not update the client inventory/world: "
      + JSON.stringify(results.worldActions.bucketEmptyAttempt));
  }
  await queryWorldJournal(observer, "player-bucket-empty", bucketX, bucketY, bucketZ,
    "minecraft:water", "minecraft:water");
  await legit.bot.equip(emptyBucket, "hand");
  // The player is already within normal interaction reach of the water
  // source from the position used to empty the bucket. Avoid an RCON teleport:
  // the scripted client's local physics can continue integrating stale
  // velocity after a server-side teleport and move it out of reach.
  legit.bot.clearControlStates();
  const playerPositionBeforeFill = legit.bot.entity.position.toString();
  waterSource = legit.bot.blockAt(new Vec3(bucketX, bucketY, bucketZ));
  if (!waterSource || waterSource.name !== "water") {
    throw new Error("Water source disappeared before bucket-fill interaction: "
      + (waterSource?.name ?? "unknown"));
  }
  const bucketBeforeFill = legit.bot.inventory.items().filter(item => item.name === "bucket")
    .reduce((sum, item) => sum + item.count, 0);
  await legit.bot.lookAt(new Vec3(bucketX + 0.5, bucketY + 0.5, bucketZ + 0.5), true);
  await sleep(150);
  await legit.bot.activateItem();
  await sleep(900);
  let filledSource = legit.bot.blockAt(new Vec3(bucketX, bucketY, bucketZ));
  let waterBucketAfterFill = legit.bot.inventory.items().filter(item => item.name === "water_bucket")
    .reduce((sum, item) => sum + item.count, 0);
  let emptyBucketAfterFill = legit.bot.inventory.items().filter(item => item.name === "bucket")
    .reduce((sum, item) => sum + item.count, 0);
  const useItemAttempt = {
    playerPositionBefore: playerPositionBeforeFill,
    playerPositionAfter: legit.bot.entity.position.toString(),
    sourceAfter: filledSource?.name ?? null,
    emptyBucketAfter: emptyBucketAfterFill,
    waterBucketAfter: waterBucketAfterFill
  };
  // Inventory replacement is the authoritative acknowledgement for a
  // successful bucket use. The client block cache can lag behind that
  // acknowledgement, so do not repeat the action merely because blockAt()
  // still reports the old source-water state.
  const bucketFillSucceeded = () => waterBucketAfterFill >= 1
    && emptyBucketAfterFill < bucketBeforeFill;
  // Retry the same vanilla use-item interaction once, without moving the
  // player or invoking Mineflayer's private generic placement helper.
  if (!bucketFillSucceeded()) {
    await legit.bot.lookAt(new Vec3(bucketX + 0.5, bucketY + 0.5, bucketZ + 0.5), true);
    await sleep(150);
    await legit.bot.activateItem();
    await sleep(900);
    filledSource = legit.bot.blockAt(new Vec3(bucketX, bucketY, bucketZ));
    waterBucketAfterFill = legit.bot.inventory.items().filter(item => item.name === "water_bucket")
      .reduce((sum, item) => sum + item.count, 0);
    emptyBucketAfterFill = legit.bot.inventory.items().filter(item => item.name === "bucket")
      .reduce((sum, item) => sum + item.count, 0);
  }
  results.worldActions.bucketFillAttempt = {
    heldItem: legit.bot.heldItem?.name ?? null,
    playerPosition: legit.bot.entity.position.toString(),
    sourceBefore: waterSource?.name ?? null,
    sourceAfter: filledSource?.name ?? null,
    emptyBucketBefore: bucketBeforeFill,
    emptyBucketAfter: emptyBucketAfterFill,
    waterBucketAfter: waterBucketAfterFill,
    useItemAttempt
  };
  results.worldActions.bucketFillAttempt.clientBlockUpdateObserved = filledSource?.name === "air";
  if (!bucketFillSucceeded()) {
    throw new Error("Player bucket-fill interaction failed: "
      + JSON.stringify(results.worldActions.bucketFillAttempt));
  }
  // A source block can be immediately replenished by adjacent flowing
  // water after a successful bucket pickup. The inventory swap above proves
  // the player interaction; the latest journal entry may therefore be the
  // subsequent fluid-level transition rather than the transient AIR state.
  const bucketFillJournal = await queryWorldJournal(observer, "player-bucket-fill",
    bucketX, bucketY, bucketZ, "minecraft:water", "minecraft:water");
  results.worldActions.bucketFillFollowupFlowObserved =
    Boolean(bucketFillJournal.journal && /minecraft:water\\[level=\\d+\\] -> minecraft:water\\[level=\\d+\\]/.test(bucketFillJournal.journal));
  results.worldActions.bucketEmpty = true;
  results.worldActions.bucketFill = true;

  // Exercise CauldronLevelChangeEvent through a real player water-bucket action.
  const cauldronX = base.x + 3;
  const cauldronY = base.y;
  const cauldronZ = base.z + 1;
  await sendServerCommand("setblock " + cauldronX + " " + cauldronY + " " + cauldronZ + " minecraft:cauldron");
  await sendServerCommand("give VoltLegitBot minecraft:water_bucket 1");
  await sendServerCommand("tp VoltLegitBot " + (cauldronX + 0.5) + " " + cauldronY + " " + (cauldronZ - 0.5));
  await legit.bot.waitForChunksToLoad();
  await sleep(300);
  const cauldronBucket = legit.bot.inventory.items().find(item => item.name === "water_bucket");
  if (!cauldronBucket) throw new Error("Cauldron fixture water bucket was not delivered");
  await legit.bot.equip(cauldronBucket, "hand");
  await sleep(200);
  const emptyCauldron = legit.bot.blockAt(new Vec3(cauldronX, cauldronY, cauldronZ));
  if (!emptyCauldron || emptyCauldron.name !== "cauldron") {
    throw new Error("Could not prepare empty cauldron fixture");
  }
  await legit.bot.activateBlock(emptyCauldron, new Vec3(0, 1, 0), new Vec3(0.5, 1, 0.5));
  await sleep(700);
  const filledCauldron = legit.bot.blockAt(new Vec3(cauldronX, cauldronY, cauldronZ));
  const cauldronLevel = Number(filledCauldron?.getProperties?.().level ?? 0);
  if (!filledCauldron || filledCauldron.name !== "water_cauldron" || cauldronLevel !== 3) {
    throw new Error("Player water-bucket cauldron fill did not reach level 3: "
      + (filledCauldron?.name ?? "missing") + " level=" + cauldronLevel);
  }
  results.worldActions.cauldronFill = true;
  await queryWorldJournal(observer, "cauldron-water-fill", cauldronX, cauldronY, cauldronZ,
    "minecraft:water_cauldron", "water_cauldron");

  // Door and trapdoor toggles are player-driven BlockData changes rather than
  // block-place/break events. Verify the delayed interaction observer journals them.
  const doorX = base.x + 5;
  const doorY = base.y;
  const doorZ = base.z + 1;
  await sendServerCommand("setblock " + doorX + " " + doorY + " " + doorZ
    + " minecraft:oak_door[facing=north,half=lower,hinge=left,open=false,powered=false]");
  await sendServerCommand("setblock " + doorX + " " + (doorY + 1) + " " + doorZ
    + " minecraft:oak_door[facing=north,half=upper,hinge=left,open=false,powered=false]");
  await sendServerCommand("tp VoltLegitBot " + (doorX + 0.5) + " " + doorY + " " + (doorZ - 0.5));
  await legit.bot.waitForChunksToLoad();
  await sleep(300);
  const closedDoor = legit.bot.blockAt(new Vec3(doorX, doorY, doorZ));
  if (!closedDoor || closedDoor.name !== "oak_door") throw new Error("Could not prepare oak door fixture");
  await legit.bot.activateBlock(closedDoor, new Vec3(0, 1, 0), new Vec3(0.5, 1, 0.5));
  await sleep(350);
  const openedDoor = legit.bot.blockAt(new Vec3(doorX, doorY, doorZ));
  if (String(openedDoor?.getProperties?.().open) !== "true") {
    throw new Error("Player interaction did not open the oak door");
  }
  results.worldActions.doorOpen = true;
  await queryWorldJournal(observer, "player-door-open", doorX, doorY, doorZ, "open=true", "open=true");

  const trapdoorX = base.x + 6;
  const trapdoorY = base.y;
  const trapdoorZ = base.z + 1;
  await sendServerCommand("setblock " + trapdoorX + " " + trapdoorY + " " + trapdoorZ
    + " minecraft:oak_trapdoor[facing=north,half=bottom,open=false,powered=false,waterlogged=false]");
  await sendServerCommand("tp VoltLegitBot " + (trapdoorX + 0.5) + " " + trapdoorY + " " + (trapdoorZ - 0.5));
  await legit.bot.waitForChunksToLoad();
  await sleep(250);
  const closedTrapdoor = legit.bot.blockAt(new Vec3(trapdoorX, trapdoorY, trapdoorZ));
  if (!closedTrapdoor || closedTrapdoor.name !== "oak_trapdoor") {
    throw new Error("Could not prepare oak trapdoor fixture");
  }
  await legit.bot.activateBlock(closedTrapdoor, new Vec3(0, 1, 0), new Vec3(0.5, 1, 0.5));
  await sleep(350);
  const openedTrapdoor = legit.bot.blockAt(new Vec3(trapdoorX, trapdoorY, trapdoorZ));
  if (String(openedTrapdoor?.getProperties?.().open) !== "true") {
    throw new Error("Player interaction did not open the oak trapdoor");
  }
  results.worldActions.trapdoorOpen = true;
  await queryWorldJournal(observer, "player-trapdoor-open", trapdoorX, trapdoorY, trapdoorZ,
    "open=true", "open=true");

  // Bonemeal a young crop to exercise BlockFertilizeEvent and BlockGrowEvent.
  const cropX = base.x + 7;
  const cropY = base.y;
  const cropZ = base.z + 1;
  await sendServerCommand("setblock " + cropX + " " + (cropY - 1) + " " + cropZ
    + " minecraft:farmland[moisture=7]");
  await sendServerCommand("setblock " + cropX + " " + cropY + " " + cropZ + " minecraft:wheat[age=0]");
  await sendServerCommand("give VoltLegitBot minecraft:bone_meal 16");
  await sendServerCommand("tp VoltLegitBot " + (cropX + 0.5) + " " + cropY + " " + (cropZ - 0.5));
  await legit.bot.waitForChunksToLoad();
  await sleep(250);
  const boneMeal = legit.bot.inventory.items().find(item => item.name === "bone_meal");
  const youngCrop = legit.bot.blockAt(new Vec3(cropX, cropY, cropZ));
  if (!boneMeal || !youngCrop || youngCrop.name !== "wheat") {
    throw new Error("Could not prepare crop growth fixture");
  }
  await legit.bot.equip(boneMeal, "hand");
  await sleep(150);
  await legit.bot.activateBlock(youngCrop, new Vec3(0, 1, 0), new Vec3(0.5, 1, 0.5));
  await sleep(700);
  const grownCrop = legit.bot.blockAt(new Vec3(cropX, cropY, cropZ));
  const cropAge = Number(grownCrop?.getProperties?.().age ?? 0);
  if (!grownCrop || grownCrop.name !== "wheat" || cropAge <= 0) {
    throw new Error("Bonemeal did not advance the wheat crop: age=" + cropAge);
  }
  results.worldActions.cropGrowth = true;
  await queryWorldJournal(observer, "bonemeal-crop-growth", cropX, cropY, cropZ, "age=", "age=");

  // Trigger a server-side piston mutation, which must be observed as a
  // multi-coordinate indirect world change rather than a player placement.
  const pistonX = base.x + 4;
  const pistonY = base.y - 1;
  const pistonZ = base.z + 2;
  await sendServerCommand("setblock " + pistonX + " " + pistonY + " " + pistonZ + " minecraft:piston[facing=east]");
  await sendServerCommand("setblock " + (pistonX + 1) + " " + pistonY + " " + pistonZ + " minecraft:stone");
  await sendServerCommand("setblock " + (pistonX + 2) + " " + pistonY + " " + pistonZ + " minecraft:air");
  await sendServerCommand("setblock " + pistonX + " " + pistonY + " " + (pistonZ - 1) + " minecraft:redstone_block");
  await sleep(1_500);
  const pistonMovedBlock = legit.bot.blockAt(new Vec3(pistonX + 2, pistonY, pistonZ));
  const pistonSourceBlock = legit.bot.blockAt(new Vec3(pistonX + 1, pistonY, pistonZ));
  const pistonBaseBlock = legit.bot.blockAt(new Vec3(pistonX, pistonY, pistonZ));
  const pistonExtended = String(pistonBaseBlock?.getProperties?.().extended ?? false) === "true";
  if (!pistonMovedBlock || pistonMovedBlock.name !== "stone"
      || !pistonSourceBlock || pistonSourceBlock.name !== "piston_head"
      || !pistonBaseBlock || pistonBaseBlock.name !== "piston" || !pistonExtended) {
    throw new Error("Piston fixture did not complete: moved="
      + (pistonMovedBlock?.name ?? "missing") + ", head=" + (pistonSourceBlock?.name ?? "missing")
      + ", base=" + (pistonBaseBlock?.name ?? "missing") + ", extended=" + pistonExtended);
  }
  results.worldActions.pistonExtend = true;
  await queryWorldJournal(observer, "piston-base-extend", pistonX, pistonY, pistonZ,
    "minecraft:piston", "extended=true");
  await queryWorldJournal(observer, "piston-head-extend", pistonX + 1, pistonY, pistonZ,
    "minecraft:piston_head", "minecraft:piston_head");
  await queryWorldJournal(observer, "piston-payload-extend", pistonX + 2, pistonY, pistonZ,
    "minecraft:stone", "minecraft:stone");
  // Remove the first fixture's power source so it cannot quasi-connect to
  // the separate sticky-piston regression case through the solid test pad.
  await sendServerCommand("setblock " + pistonX + " " + pistonY + " " + (pistonZ - 1) + " minecraft:air");
  await sleep(500);

  // Exercise sticky-piston retraction, which reverses a prior multi-block move.
  const stickyX = base.x + 4;
  const stickyY = base.y - 1;
  const stickyZ = base.z - 2;
  await sendServerCommand("setblock " + stickyX + " " + stickyY + " " + stickyZ + " minecraft:sticky_piston[facing=east]");
  await sendServerCommand("setblock " + (stickyX + 1) + " " + stickyY + " " + stickyZ + " minecraft:stone");
  await sendServerCommand("setblock " + (stickyX + 2) + " " + stickyY + " " + stickyZ + " minecraft:air");
  await sendServerCommand("setblock " + stickyX + " " + stickyY + " " + (stickyZ - 1) + " minecraft:redstone_block");
  await sleep(1_000);
  const stickyExtendedBlock = legit.bot.blockAt(new Vec3(stickyX + 2, stickyY, stickyZ));
  const stickyHead = legit.bot.blockAt(new Vec3(stickyX + 1, stickyY, stickyZ));
  const stickyBase = legit.bot.blockAt(new Vec3(stickyX, stickyY, stickyZ));
  if (!stickyExtendedBlock || stickyExtendedBlock.name !== "stone"
      || !stickyHead || stickyHead.name !== "piston_head"
      || !stickyBase || String(stickyBase.getProperties?.().extended ?? false) !== "true") {
    throw new Error("Sticky piston did not extend its payload, head and base");
  }
  await queryWorldJournal(observer, "sticky-piston-base-extend", stickyX, stickyY, stickyZ,
    "minecraft:sticky_piston", "extended=true");
  await queryWorldJournal(observer, "sticky-piston-head-extend", stickyX + 1, stickyY, stickyZ,
    "minecraft:piston_head", "minecraft:piston_head");
  await sendServerCommand("setblock " + stickyX + " " + stickyY + " " + (stickyZ - 1) + " minecraft:air");
  let stickyRetractedBlock = null;
  let stickyDestination = null;
  let stickyRetractedBase = null;
  // Wait for the actual server tick transition instead of assuming that a
  // one-second wall-clock delay always contains a completed Paper tick.
  for (let attempt = 0; attempt < 50; attempt++) {
    stickyRetractedBlock = legit.bot.blockAt(new Vec3(stickyX + 1, stickyY, stickyZ));
    stickyDestination = legit.bot.blockAt(new Vec3(stickyX + 2, stickyY, stickyZ));
    stickyRetractedBase = legit.bot.blockAt(new Vec3(stickyX, stickyY, stickyZ));
    if (stickyRetractedBlock?.name === "stone"
        && stickyDestination?.name === "air"
        && String(stickyRetractedBase?.getProperties?.().extended ?? true) === "false") break;
    await sleep(100);
  }
  results.worldActions.stickyPistonRetractState = {
    base: stickyRetractedBase?.name ?? null,
    extended: stickyRetractedBase?.getProperties?.().extended ?? null,
    pulledPayload: stickyRetractedBlock?.name ?? null,
    destination: stickyDestination?.name ?? null
  };
  if (!stickyRetractedBlock || stickyRetractedBlock.name !== "stone"
      || !stickyDestination || stickyDestination.name !== "air"
      || !stickyRetractedBase
      || String(stickyRetractedBase.getProperties?.().extended ?? true) !== "false") {
    throw new Error("Sticky piston did not retract its payload and reset its base: "
      + JSON.stringify(results.worldActions.stickyPistonRetractState));
  }
  await sleep(500);
  results.worldActions.pistonRetract = true;
  await queryWorldJournal(observer, "sticky-piston-base-retract", stickyX, stickyY, stickyZ,
    "minecraft:sticky_piston", "extended=false");
  await queryWorldJournal(observer, "sticky-piston-payload-retract", stickyX + 1, stickyY, stickyZ,
    "minecraft:stone", "minecraft:stone");

  // Exercise sponge absorption and its multi-coordinate world mutations.
  // Reuse the exact support/target geometry that already passed the
  // legitimate stone-place interaction above. This isolates sponge-item
  // behavior from reach, collision, and ray-tracing differences.
  const spongeX = supportX;
  const spongeWaterX = spongeX - 1;
  const spongeWaterY = supportY + 1;
  const spongeWaterZ = supportZ;
  // Rebuild this fixture explicitly instead of relying on the shared pad:
  // the prior world-action cases may have changed neighboring blocks.
  await sendServerCommand("gamemode survival VoltLegitBot");
  await sendServerCommand("setblock " + spongeX + " " + (spongeWaterY - 1) + " " + spongeWaterZ + " minecraft:stone");
  await sendServerCommand("setblock " + spongeX + " " + spongeWaterY + " " + spongeWaterZ + " minecraft:air");
  await sendServerCommand("fill " + spongeX + " " + (spongeWaterY + 1) + " " + spongeWaterZ
    + " " + spongeX + " " + (spongeWaterY + 3) + " " + spongeWaterZ + " minecraft:air");
  const spongeSupport = legit.bot.blockAt(new Vec3(spongeX, spongeWaterY - 1, spongeWaterZ));
  if (!spongeSupport || spongeSupport.name !== "stone") {
    throw new Error("Sponge fixture support was not available after reset: " + (spongeSupport?.name ?? "missing"));
  }
  // Place the sponge on a dry target first. Placing it directly into water
  // can turn it wet in the same server tick, racing Mineflayer's blockUpdate
  // acknowledgement and making a successful interaction look like a timeout.
  // Introduce adjacent water only after the real player placement is acknowledged,
  // so placement and absorption are independently verified.
  await sendServerCommand("give VoltLegitBot minecraft:sponge 1");
  // Stand in the adjacent Z cell, not two cells away, while keeping the
  // target sponge cell outside the player bounding box.
  await sendServerCommand("setblock " + spongeX + " " + spongeWaterY + " " + spongeWaterZ + " minecraft:air");
  await sendServerCommand("tp VoltLegitBot " + (spongeX + 1.5) + " " + spongeWaterY + " " + (spongeWaterZ + 0.5));
  await sleep(500);
  await legit.bot.waitForChunksToLoad();
  // RCON teleports can leave a short-lived local velocity in the synthetic
  // client. Stop all controls and allow the authoritative position to settle
  // before attempting the interaction.
  legit.bot.clearControlStates();
  await sleep(500);
  const spongeItem = legit.bot.inventory.items().find(item => item.name === "sponge");
  if (!spongeItem) throw new Error("Could not equip sponge for the real player-place fixture");
  await legit.bot.equip(spongeItem, "hand");
  await sleep(150);
  if (legit.bot.heldItem?.name !== "sponge") {
    throw new Error("Sponge was not selected in the player's active hand: "
      + (legit.bot.heldItem?.name ?? "empty"));
  }
  const spongePreflight = {
    playerPosition: legit.bot.entity.position.toString(),
    heldItem: legit.bot.heldItem.name,
    support: legit.bot.blockAt(new Vec3(spongeX, spongeWaterY - 1, spongeWaterZ))?.name ?? null,
    target: legit.bot.blockAt(new Vec3(spongeX, spongeWaterY, spongeWaterZ))?.name ?? null,
    selectedItem: String(await sendServerCommand("data get entity VoltLegitBot SelectedItem"))
  };
  results.worldActions.spongePlacementPreflight = spongePreflight;
  if (spongePreflight.support !== "stone" || spongePreflight.target !== "air") {
    throw new Error("Sponge fixture preflight failed: " + JSON.stringify(spongePreflight));
  }
  // Aim at the center of the support's top face (the actual click surface),
  // not the center of the air cell above it.
  await legit.bot.lookAt(new Vec3(spongeX + 0.5, spongeWaterY, spongeWaterZ + 0.5), true);
  await sleep(250);
  let spongePlacementError = null;
  try {
    await withTimeout(legit.bot.placeBlock(spongeSupport, new Vec3(0, 1, 0)), 10_000,
      "legitimate dry sponge placement");
  } catch (error) {
    spongePlacementError = error;
  }
  // The actor's Mineflayer cache is not authoritative. Verify the actual
  // Paper world through RCON, then separately wait for the observer/client
  // replication path used by the anticheat checks.
  let serverConfirmedSponge = false;
  let placedSponge = null;
  for (let attempt = 0; attempt < 20; attempt++) {
    const confirmation = String(await sendServerCommand(
      "execute if block " + spongeX + " " + spongeWaterY + " " + spongeWaterZ
        + " minecraft:sponge run data get entity VoltLegitBot Pos"));
    // A nested data query returns an RCON response only when the block
    // predicate succeeds, unlike nested say output which RCON may not echo.
    serverConfirmedSponge = confirmation.includes("has the following entity data")
      || confirmation.includes("Pos:");
    placedSponge = legit.bot.blockAt(new Vec3(spongeX, spongeWaterY, spongeWaterZ));
    if (serverConfirmedSponge) break;
    await sleep(100);
  }
  results.worldActions.spongePlacementVerification = {
    serverConfirmed: serverConfirmedSponge,
    clientObserved: placedSponge?.name === "sponge",
    clientError: spongePlacementError?.message ?? null
  };
  if (!serverConfirmedSponge) {
    const pos = legit.bot.entity?.position;
    throw new Error("Paper did not accept legitimate sponge placement: "
      + (spongePlacementError?.message ?? "no block update")
      + "; clientObserved=" + (placedSponge?.name ?? "missing")
      + "; player=" + (pos ? pos.toString() : "unknown"));
  }
  if (!placedSponge || placedSponge.name !== "sponge") {
    for (let attempt = 0; attempt < 20; attempt++) {
      placedSponge = legit.bot.blockAt(new Vec3(spongeX, spongeWaterY, spongeWaterZ));
      if (placedSponge?.name === "sponge") break;
      await sleep(100);
    }
  }
  if (!placedSponge || placedSponge.name !== "sponge") {
    throw new Error("Paper accepted sponge placement but the actor did not receive the block update");
  }
  await sendServerCommand("setblock " + spongeWaterX + " " + spongeWaterY + " " + spongeWaterZ + " minecraft:water");
  let wetSponge = null;
  let absorbedWater = null;
  for (let attempt = 0; attempt < 30; attempt++) {
    wetSponge = legit.bot.blockAt(new Vec3(spongeX, spongeWaterY, spongeWaterZ));
    absorbedWater = legit.bot.blockAt(new Vec3(spongeWaterX, spongeWaterY, spongeWaterZ));
    if (wetSponge?.name === "wet_sponge" && absorbedWater?.name === "air") break;
    await sleep(100);
  }
  if (!wetSponge || wetSponge.name !== "wet_sponge" || !absorbedWater || absorbedWater.name !== "air") {
    throw new Error("Sponge absorption fixture did not complete: sponge="
      + (wetSponge?.name ?? "missing") + ", water=" + (absorbedWater?.name ?? "missing"));
  }
  results.worldActions.spongeAbsorption = true;
  await queryWorldJournal(observer, "sponge-water-absorbed", spongeWaterX, spongeWaterY, spongeWaterZ,
    "minecraft:air", "minecraft:air");
  await queryWorldJournal(observer, "sponge-wet-state", spongeWaterX + 1, spongeWaterY, spongeWaterZ,
    "minecraft:wet_sponge", "minecraft:wet_sponge");

  // Exercise falling-block entity conversion and EntityChangeBlockEvent.
  const fallingX = base.x + 6;
  const fallingY = base.y + 1;
  const fallingZ = base.z - 6;
  await sendServerCommand("setblock " + fallingX + " " + fallingY + " " + fallingZ + " minecraft:sand");
  await sleep(1_000);
  const landedSand = legit.bot.blockAt(new Vec3(fallingX, base.y, fallingZ));
  if (!landedSand || landedSand.name !== "sand") {
    throw new Error("Falling-block fixture did not settle on the test pad: "
      + (landedSand?.name ?? "missing"));
  }
  results.worldActions.fallingBlock = true;
  await queryWorldJournal(observer, "falling-block-landed", fallingX, base.y, fallingZ,
    "minecraft:sand", "minecraft:sand");

  // Exercise redstone wire power propagation and its indirect BlockRedstoneEvent.
  const redstoneX = base.x + 4;
  const redstoneY = base.y;
  const redstoneZ = base.z + 6;
  await sendServerCommand("setblock " + redstoneX + " " + redstoneY + " " + redstoneZ + " minecraft:redstone_wire");
  await sendServerCommand("setblock " + (redstoneX - 1) + " " + redstoneY + " " + redstoneZ + " minecraft:redstone_block");
  await sleep(750);
  const poweredWire = legit.bot.blockAt(new Vec3(redstoneX, redstoneY, redstoneZ));
  const wirePower = Number(poweredWire?.getProperties?.().power ?? 0);
  if (!poweredWire || poweredWire.name !== "redstone_wire" || wirePower < 1) {
    throw new Error("Redstone fixture did not become powered; observed power=" + wirePower);
  }
  results.worldActions.redstonePower = true;
  await queryWorldJournal(observer, "redstone-wire-powered", redstoneX, redstoneY, redstoneZ,
    "minecraft:redstone_wire", "power=");

  // Exercise fluid spread and the server-side BlockFromToEvent.
  const waterX = base.x + 6;
  const waterY = base.y;
  const waterZ = base.z + 4;
  // Use a vertical flow into a supported air cell. It exercises the same
  // BlockFromToEvent path without relying on horizontal flow distance or
  // neighboring terrain shape.
  await sendServerCommand("setblock " + waterX + " " + (waterY - 1) + " " + waterZ + " minecraft:stone");
  await sendServerCommand("fill " + waterX + " " + waterY + " " + waterZ
    + " " + waterX + " " + (waterY + 3) + " " + waterZ + " minecraft:air");
  await sendServerCommand("setblock " + waterX + " " + (waterY + 1) + " " + waterZ + " minecraft:water");
  let flowedWater = null;
  let sourceWater = null;
  for (let attempt = 0; attempt < 50; attempt++) {
    flowedWater = legit.bot.blockAt(new Vec3(waterX, waterY, waterZ));
    sourceWater = legit.bot.blockAt(new Vec3(waterX, waterY + 1, waterZ));
    if (flowedWater?.name === "water") break;
    await sleep(100);
  }
  if (!flowedWater || flowedWater.name !== "water") {
    throw new Error("Water flow fixture did not reach its lower cell: destination="
      + (flowedWater?.name ?? "missing") + ", source=" + (sourceWater?.name ?? "missing"));
  }
  results.worldActions.fluidFlow = true;
  await queryWorldJournal(observer, "fluid-flow-destination", waterX, waterY, waterZ,
    "minecraft:water", "minecraft:water");

  // Trigger a bounded TNT explosion on the disposable pad to cover indirect
  // multi-block destruction. The player remains outside the blast radius.
  const blastX = base.x + 7;
  const blastY = base.y;
  const blastZ = base.z - 7;
  await sendServerCommand("setblock " + blastX + " " + blastY + " " + blastZ + " minecraft:stone");
  await sendServerCommand("summon minecraft:tnt " + (blastX + 0.5) + " " + (blastY + 1) + " " + (blastZ + 0.5));
  await sleep(5_000);
  const explodedBlock = legit.bot.blockAt(new Vec3(blastX, blastY, blastZ));
  if (!explodedBlock || explodedBlock.name !== "air") {
    throw new Error("Explosion fixture did not destroy its target block: "
      + (explodedBlock?.name ?? "missing"));
  }
  results.worldActions.explosion = true;
  await queryWorldJournal(observer, "explosion-destroyed-block", blastX, blastY, blastZ,
    "minecraft:air", "minecraft:air");

  // Exercise tracked non-player entity spawn, teleport and removal lifecycle.
  const entityX = base.x + 2;
  const entityY = base.y + 1;
  const entityZ = base.z + 2;
  const spawnedEntity = await sendServerCommand(
    "summon minecraft:armor_stand " + entityX + " " + entityY + " " + entityZ
      + ' {Tags:["volt_ci_entity"]}');
  if (!String(spawnedEntity).toLowerCase().includes("summoned")) {
    throw new Error("Could not summon entity lifecycle fixture: " + spawnedEntity);
  }
  await sleep(500);
  const trackedEntity = Object.values(legit.bot.entities).find(entity => entity.name === "armor_stand"
    && Math.abs(entity.position.x - entityX) < 2
    && Math.abs(entity.position.y - entityY) < 2
    && Math.abs(entity.position.z - entityZ) < 2);
  if (!trackedEntity) throw new Error("Tagged armor stand was not tracked by the legitimate client");
  results.entityLifecycle = { entityId: trackedEntity.id, spawned: true };
  // Summoned entities are centered in their block cell by the server.
  await queryEntityJournal(legit, "entity-spawn", trackedEntity.id, false, entityX + 0.5);
  const teleportedEntity = await sendServerCommand(
    "tp @e[tag=volt_ci_entity,limit=1] " + (entityX + 1) + " " + entityY + " " + entityZ);
  if (!String(teleportedEntity).toLowerCase().includes("teleported")) {
    throw new Error("Could not teleport entity lifecycle fixture: " + teleportedEntity);
  }
  await sleep(500);
  await queryEntityJournal(legit, "entity-teleport", trackedEntity.id, false, entityX + 1.5);
  const removedEntity = await sendServerCommand("kill @e[tag=volt_ci_entity,limit=1]");
  if (!String(removedEntity).toLowerCase().includes("killed")) {
    throw new Error("Could not remove entity lifecycle fixture: " + removedEntity);
  }
  await sleep(500);
  await queryEntityJournal(legit, "entity-removal", trackedEntity.id, true);
  results.entityLifecycle = { ...results.entityLifecycle, teleported: true, removed: true };

  // Restore only the touched fixture coordinates. Avoid a large fill here:
  // mass block-update packets would evict the short per-viewer rewind history.
  await sendServerCommand("setblock " + supportX + " " + (supportY + 1) + " " + supportZ + " minecraft:air");
  await sendServerCommand("fill " + (bucketX - 1) + " " + bucketY + " " + (bucketZ - 1)
    + " " + (bucketX + 1) + " " + bucketY + " " + (bucketZ + 1) + " minecraft:air");
  await sendServerCommand("setblock " + pistonX + " " + pistonY + " " + pistonZ + " minecraft:stone");
  await sendServerCommand("setblock " + (pistonX + 1) + " " + pistonY + " " + pistonZ + " minecraft:stone");
  await sendServerCommand("setblock " + (pistonX + 2) + " " + pistonY + " " + pistonZ + " minecraft:stone");
  await sendServerCommand("setblock " + pistonX + " " + pistonY + " " + (pistonZ - 1) + " minecraft:stone");
  await sendServerCommand("setblock " + stickyX + " " + stickyY + " " + stickyZ + " minecraft:stone");
  await sendServerCommand("setblock " + (stickyX + 1) + " " + stickyY + " " + stickyZ + " minecraft:stone");
  await sendServerCommand("setblock " + (stickyX + 2) + " " + stickyY + " " + stickyZ + " minecraft:stone");
  await sendServerCommand("setblock " + stickyX + " " + stickyY + " " + (stickyZ - 1) + " minecraft:stone");
  await sendServerCommand("fill " + (spongeWaterX - 1) + " " + spongeWaterY + " " + (spongeWaterZ - 1)
    + " " + (spongeWaterX + 1) + " " + spongeWaterY + " " + (spongeWaterZ + 1) + " minecraft:air");
  await sendServerCommand("setblock " + fallingX + " " + base.y + " " + fallingZ + " minecraft:air");
  await sendServerCommand("setblock " + fallingX + " " + fallingY + " " + fallingZ + " minecraft:air");
  await sendServerCommand("setblock " + redstoneX + " " + redstoneY + " " + redstoneZ + " minecraft:air");
  await sendServerCommand("setblock " + (redstoneX - 1) + " " + redstoneY + " " + redstoneZ + " minecraft:air");
  await sendServerCommand("fill " + (waterX - 1) + " " + waterY + " " + (waterZ - 1)
    + " " + (waterX + 1) + " " + waterY + " " + (waterZ + 1) + " minecraft:air");
  await sendServerCommand("setblock " + blastX + " " + blastY + " " + blastZ + " minecraft:air");
  await sendServerCommand("setworldspawn 0 64 0");
  await sendServerCommand("tp VoltLegitBot 0.5 64 0.5");
  await sleep(500);

  // World mutation checks are complete; release the observer before movement/load tests.
  observer.bot.quit("world replication checks complete");
  await sleep(500);

  // A small, repeatable survival movement sequence with pauses and direction changes.
  legit.bot.setControlState("forward", true);
  await driveWithInput(legit.bot, { forward: true }, 1_500);
  legit.bot.setControlState("sprint", true);
  await driveWithInput(legit.bot, { forward: true, sprint: true }, 1_000);
  legit.bot.setControlState("jump", true);
  await driveWithInput(legit.bot, { forward: true, sprint: true, jump: true }, 250);
  legit.bot.setControlState("jump", false);
  await driveWithInput(legit.bot, { forward: true, sprint: true }, 750);
  legit.bot.setControlState("forward", false);
  legit.bot.setControlState("sprint", false);
  legit.bot.look(Math.PI / 2, 0, true);
  await sleep(500);
  legit.bot.setControlState("back", true);
  await driveWithInput(legit.bot, { backward: true }, 500);
  legit.bot.clearControlStates();
  await driveWithInput(legit.bot, {}, 250);
  await sleep(500);
  console.log("[harness] exporting legitimate movement trace");
  await exportMovementTrace(legit, true);
  await captureViolationReview(legit);

  console.log("[harness] connecting adversarial client");
  adversarial = await connect("VoltModifiedBot", "adversarial");
  results.clients.push(adversarial.record);

  // Put the adversarial client above the known test pad. This isolates the
  // movement detector from natural-spawn falling and gives Paper a stable,
  // loaded collision fixture before the synthetic speed trace begins.
  await sendServerCommand("tp VoltModifiedBot 0.5 65.5 0.5");
  await sleep(500);
  // Send sustained above-vanilla horizontal movement through the real
  // protocol client. Keep each individual step below Paper's own gross
  // moved-too-quickly rejection so SourceVolt, not vanilla Paper, is tested.
  const start = adversarial.bot.entity.position.clone();
  for (let i = 1; i <= 40; i++) {
    adversarial.bot._client.write("position", {
      x: start.x + i * 0.6,
      y: start.y,
      z: start.z,
      flags: { onGround: false, hasHorizontalCollision: false }
    });
    adversarial.record.packetsSent++;
    await sleep(50);
  }
  await sleep(1_000);
  await exportMovementTrace(adversarial, true);
  await captureViolationReview(adversarial);
  // The current Paper movement predictor is shadow calibration telemetry:
  // it deliberately does not create VL or punishment evidence. Validate that
  // the synthetic modified client produces a clearly separated residual
  // distribution, while the legitimate trace remains the false-positive
  // baseline. Do not mistake telemetry for a live cheat detection.
  await collectMovementResiduals();
  const legitimateResidual = results.movementResiduals.find(item =>
    item.file.startsWith("VoltLegitBot-"));
  const modifiedResidual = results.movementResiduals.find(item =>
    item.file.startsWith("VoltModifiedBot-"));
  if (!legitimateResidual || legitimateResidual.sampleCount < 20) {
    throw new Error("Legitimate movement calibration trace is missing or too short");
  }
  if (!modifiedResidual || modifiedResidual.sampleCount < 8) {
    throw new Error("Modified movement calibration trace is missing or too short");
  }
  if (modifiedResidual.p95 <= legitimateResidual.p95 + 0.15) {
    throw new Error("Modified movement telemetry did not separate from the legitimate baseline: "
      + JSON.stringify({ legitimate: legitimateResidual, modified: modifiedResidual }));
  }
  results.movementCalibrationComparison = {
    mode: "shadow-telemetry-only",
    detectionClaimed: false,
    legitimateP95: legitimateResidual.p95,
    modifiedP95: modifiedResidual.p95,
    separation: modifiedResidual.p95 - legitimateResidual.p95,
    passed: true
  };
  await sampleServerMetrics("after-adversarial-sequence");

  // Free the two scenario slots before testing the full configured capacity.
  for (const item of [legit, observer, adversarial]) {
    item.bot.clearControlStates();
    item.bot.quit("scenario phase complete");
  }
  await sleep(750);

  const loadStages = (process.env.LOAD_STAGES ?? "1,20")
    .split(",").map(value => Number(value.trim())).filter(value => Number.isInteger(value) && value > 0);
  for (const count of loadStages) {
    console.log("[harness] running load stage: " + count + " clients");
    await runLoadStage(count);
  }

  }
  results.completed = true;
  if (process.env.MOVEMENT_ONLY !== "true") {
    results.legitimateSequence = "walk-sprint-jump-turn-reverse-idle";
    results.adversarialSequence = "40 position packets with 0.6-block horizontal increments";
  }
} catch (error) {
  results.completed = false;
  results.failures.push(String(error?.stack ?? error));
} finally {
  // Close every protocol client even after an early assertion. Leaving the
  // observer alive kept Node's event loop open until the CI job timeout.
  for (const item of [legit, observer, adversarial]) {
    try { item?.bot?.clearControlStates(); item?.bot?.quit("validation complete"); } catch {}
  }
  results.falsePositiveCandidateCount = results.violationReviews
    .filter(review => review.label.startsWith("legitimate"))
    .reduce((total, review) => total + review.violationCount, 0);
  results.adversarialViolationCount = results.violationReviews
    .filter(review => review.label === "adversarial")
    .reduce((total, review) => total + review.violationCount, 0);
  results.finishedAt = new Date().toISOString();
  if (results.failures.length) {
    await writeFile("client-harness-failure.txt", results.failures.join("\\n\\n") + "\\n");
  } else {
    await writeFile("client-harness-failure.txt", "No harness failure recorded.\\n");
  }
  await writeFile("client-harness-results.json", JSON.stringify(results, null, 2) + "\n");
}

if (!results.completed) process.exitCode = 1;
