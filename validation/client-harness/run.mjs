import mineflayer from "mineflayer";
import { writeFile } from "node:fs/promises";

const host = process.env.MC_HOST ?? "127.0.0.1";
const port = Number(process.env.MC_PORT ?? "25577");
const timeoutMs = 30_000;
const results = {
  schema: "source-anticheatvolt-client-run/v1",
  kind: "synthetic",
  host,
  port,
  startedAt: new Date().toISOString(),
  clients: [],
  failures: []
};

const sleep = ms => new Promise(resolve => setTimeout(resolve, ms));

function connect(username, label) {
  return new Promise((resolve, reject) => {
    const bot = mineflayer.createBot({
      host, port, username, auth: "offline", version: false,
      hideErrors: false
    });
    const record = { username, label, connected: false, spawned: false, packetsSent: 0, disconnectReason: null };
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
    bot.on("kicked", reason => { record.disconnectReason = String(reason); });
    bot.on("end", reason => { record.disconnectReason ??= String(reason ?? "connection ended"); });
    bot.on("error", error => { record.error = String(error); });
  });
}

let legit;
let adversarial;
try {
  legit = await connect("VoltLegitBot", "legitimate");
  results.clients.push(legit.record);

  // A small, repeatable survival movement sequence with pauses and direction changes.
  legit.bot.setControlState("forward", true);
  await sleep(1_500);
  legit.bot.setControlState("sprint", true);
  await sleep(1_000);
  legit.bot.setControlState("jump", true);
  await sleep(250);
  legit.bot.setControlState("jump", false);
  await sleep(750);
  legit.bot.setControlState("forward", false);
  legit.bot.setControlState("sprint", false);
  legit.bot.look(Math.PI / 2, 0, true);
  await sleep(500);
  legit.bot.setControlState("back", true);
  await sleep(500);
  legit.bot.clearControlStates();
  await sleep(500);

  adversarial = await connect("VoltModifiedBot", "adversarial");
  results.clients.push(adversarial.record);

  // Send deliberately impossible, monotonically increasing position updates
  // through the real protocol client. This is a synthetic adversarial trace,
  // not a claim to emulate any particular commercial cheat client.
  const start = adversarial.bot.entity.position.clone();
  for (let i = 1; i <= 40; i++) {
    adversarial.bot._client.write("position", {
      x: start.x + i * 3.0,
      y: start.y,
      z: start.z,
      onGround: false
    });
    adversarial.record.packetsSent++;
    await sleep(50);
  }
  await sleep(1_000);

  results.completed = true;
  results.legitimateSequence = "walk-sprint-jump-turn-reverse-idle";
  results.adversarialSequence = "40 position packets with 3-block horizontal increments";
} catch (error) {
  results.completed = false;
  results.failures.push(String(error?.stack ?? error));
} finally {
  for (const item of [legit, adversarial]) {
    try { item?.bot?.clearControlStates(); item?.bot?.quit("validation complete"); } catch {}
  }
  results.finishedAt = new Date().toISOString();
  await writeFile("client-harness-results.json", JSON.stringify(results, null, 2) + "\n");
}

if (!results.completed) process.exitCode = 1;
