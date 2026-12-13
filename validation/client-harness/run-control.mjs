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
  await sendServerCommand("fill -32 63 -32 32 63 32 minecraft:stone");
  await sendServerCommand("fill -32 64 -32 32 69 32 minecraft:air");
  await sampleMetrics("baseline-no-clients");
  // Match the plugin-enabled lane: build the pad at the actual Paper spawn
  // height, then pin subsequent scripted clients to that safe world spawn.
  await sendServerCommand("gamerule spawnRadius 0");
  const bootstrap = await connect("VoltControl000");
  const spawn = bootstrap.entity.position.floored();
  await sendServerCommand("fill " + (spawn.x - 32) + " " + (spawn.y - 1) + " " + (spawn.z - 32)
    + " " + (spawn.x + 32) + " " + (spawn.y - 1) + " " + (spawn.z + 32) + " minecraft:stone");
  await sendServerCommand("fill " + (spawn.x - 32) + " " + spawn.y + " " + (spawn.z - 32)
    + " " + (spawn.x + 32) + " " + (spawn.y + 5) + " " + (spawn.z + 32) + " minecraft:air");
  await sendServerCommand("setworldspawn " + spawn.x + " " + spawn.y + " " + spawn.z);
  await sendServerCommand("tp VoltControl000 " + (spawn.x + 0.5) + " " + spawn.y + " " + (spawn.z + 0.5));
  await sleep(750);
  let bootstrapAvailable = true;
  for (const count of stages) {
    const startedAt = Date.now();
    const settled = await Promise.allSettled(Array.from({ length: count }, (_, index) => {
      if (bootstrapAvailable && index === 0) {
        bootstrapAvailable = false;
        return Promise.resolve(bootstrap);
      }
      return connect("VoltControl" + String(index).padStart(3, "0"));
    }));
    const clients = settled.filter(item => item.status === "fulfilled").map(item => item.value);
    const failures = settled.filter(item => item.status === "rejected").map(item => String(item.reason));
    for (let index = 0; index < clients.length; index++) {
      const bot = clients[index];
      bot.setControlState("forward", true);
      if (index % 2 === 0) bot.setControlState("sprint", true);
      if (index % 3 === 0) bot.setControlState("jump", true);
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
