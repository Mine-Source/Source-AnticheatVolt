import mineflayer from "mineflayer";
import { Rcon } from "rcon-client";
import { writeFile } from "node:fs/promises";

const host = process.env.MC_HOST ?? "127.0.0.1";
const port = Number(process.env.MC_PORT ?? "25577");
const rconPort = Number(process.env.RCON_PORT ?? "25575");
const rconPassword = process.env.RCON_PASSWORD ?? "volt-ci-only";
const stages = (process.env.LOAD_STAGES ?? "1,20").split(",").map(Number).filter(n => Number.isInteger(n) && n > 0 && n <= 100);
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms));
const results = {
  schema: "source-anticheatvolt-control-run/v1",
  kind: "paper-without-anticheat",
  startedAt: new Date().toISOString(),
  worldSetup: null,
  stages: [],
  metrics: [],
  failures: []
};

function connect(username) {
  return new Promise((resolve, reject) => {
    const bot = mineflayer.createBot({ host, port, username, auth: "offline", version: false });
    const timer = setTimeout(() => {
      bot.quit("control timeout");
      reject(new Error(username + " did not spawn within 30 seconds"));
    }, 30_000);
    bot.once("spawn", () => {
      clearTimeout(timer);
      resolve(bot);
    });
    bot.once("error", reject);
    bot.once("kicked", reason => reject(new Error(username + " kicked: " + String(reason))));
  });
}

async function sampleMetrics(stage) {
  let rcon;
  const sample = { stage, capturedAt: new Date().toISOString(), tps: null, mspt: null, error: null };
  try {
    rcon = await Rcon.connect({ host: "127.0.0.1", port: rconPort, password: rconPassword });
    sample.tps = await rcon.send("tps");
    sample.mspt = await rcon.send("mspt");
  } catch (error) {
    sample.error = String(error?.message ?? error);
  } finally {
    try { await rcon?.end(); } catch {}
  }
  results.metrics.push(sample);
}

async function sendServerCommand(command) {
  const rcon = await Rcon.connect({ host: "127.0.0.1", port: rconPort, password: rconPassword });
  try {
    return await rcon.send(command);
  } finally {
    await rcon.end();
  }
}

try {
  await sendServerCommand("gamerule spawnRadius 0");
  await sendServerCommand("setworldspawn 0 64 0");
  const padBuilder = await connect("VoltCtrlPad");
  await padBuilder.waitForChunksToLoad();
  let padBuilderEnded = false;
  padBuilder.once("end", () => { padBuilderEnded = true; });
  const padBuilderMessages = [];
  padBuilder.on("messagestr", message => padBuilderMessages.push(String(message)));
  // Match the plugin-enabled runtime's exact 81x81 movement arena so the
  // performance comparison uses the same spawn and collision geometry.
  const floorFill = await sendServerCommand("fill -40 63 -40 40 63 40 minecraft:stone");
  const airFills = [];
  for (let y = 64; y <= 69; y++) {
    airFills.push(await sendServerCommand("fill -40 " + y + " -40 40 " + y + " 40 minecraft:air"));
  }
  let floorBlock = null;
  let airBlock = null;
  const Vec3 = padBuilder.entity.position.constructor;
  for (let attempt = 0; attempt < 20; attempt++) {
    floorBlock = padBuilder.blockAt(new Vec3(0, 63, 0));
    airBlock = padBuilder.blockAt(new Vec3(0, 64, 0));
    if (floorBlock?.name === "stone" && airBlock?.name === "air") break;
    await sleep(100);
  }
  const floorVerified = floorBlock?.name === "stone";
  const airVerified = airBlock?.name === "air";
  results.worldSetup = {
    floorFill, airFills, floorVerified, airVerified,
    observedFloorBlock: floorBlock?.name ?? null,
    observedAirBlock: airBlock?.name ?? null
  };
  if (!floorVerified || !airVerified) {
    throw new Error("Control spawn pad was not prepared: " + JSON.stringify(results.worldSetup));
  }
  await sendServerCommand("tp VoltCtrlPad 0.5 64 0.5");
  padBuilder.quit("pad setup complete");
  await sleep(500);
  if (!padBuilderEnded) throw new Error("Control pad builder did not disconnect before baseline sampling");
  await sampleMetrics("baseline-no-clients");
  for (const count of stages) {
    const startedAt = Date.now();
    const clients = [];
    const failures = [];
    // Match the plugin-enabled harness login cadence. The enabled plugin's
    // Max Player/IP guard intentionally rate-limits one shared source address;
    // both runs must use the same paced arrivals before concurrent movement.
    await sleep(4_250);
    for (let index = 0; index < count; index++) {
      try {
        clients.push(await connect("VoltControl" + String(index).padStart(3, "0")));
      } catch (error) {
        failures.push(String(error));
      }
      if (index + 1 < count) await sleep(4_250);
    }
    for (let index = 0; index < clients.length; index++) {
      const bot = clients[index];
      // Match the plugin-enabled harness's one movement packet per tick.
      const originalWrite = bot._client.write.bind(bot._client);
      bot._client.write = (name, params) => {
        if (name === "position") return;
        return originalWrite(name, params);
      };
      bot.setControlState("forward", true);
      if (index % 2 === 0) bot.setControlState("sprint", true);
    }
    if (count >= 20) {
      await writeFile("load-stage-20-active", new Date().toISOString());
    }
    await sleep(8_000);
    for (const bot of clients) bot.clearControlStates();
    await sampleMetrics("load-" + count);
    const finishedAt = Date.now();
    results.stages.push({
      requestedClients: count,
      spawnedClients: clients.length,
      failedClients: failures.length,
      failures,
      startedAtUtc: new Date(startedAt).toISOString(),
      finishedAtUtc: new Date(finishedAt).toISOString(),
      durationMs: finishedAt - startedAt,
      sampledPositions: clients.slice(0, 10).map(bot => ({
        position: bot.entity?.position?.toArray?.() ?? null
      }))
    });
    for (const bot of clients) {
      try { bot.quit("control stage complete"); } catch {}
    }
    await sleep(750);
    if (clients.length !== count) throw new Error("Control stage " + count + " spawned " + clients.length + "/" + count);
  }
} catch (error) {
  results.failures.push(String(error?.stack ?? error));
} finally {
  results.finishedAt = new Date().toISOString();
  results.completed = results.failures.length === 0;
  await writeFile("control-results.json", JSON.stringify(results, null, 2));
  if (!results.completed) process.exitCode = 1;
}
