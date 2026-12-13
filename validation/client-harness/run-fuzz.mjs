import mineflayer from "mineflayer";
import { Rcon } from "rcon-client";
import { writeFile } from "node:fs/promises";

const host = process.env.MC_HOST ?? "127.0.0.1";
const port = Number(process.env.MC_PORT ?? "25577");
const rconPort = Number(process.env.RCON_PORT ?? "25575");
const rconPassword = process.env.RCON_PASSWORD ?? "volt-ci-only";
const seed = 0x4E455454595F4655;
let state = seed >>> 0;
const packetIds = [19, 29, 41, 42, 63, 64];
const results = {
  schema: "source-anticheatvolt-netty-fuzz/v1",
  seed,
  requestedClients: 24,
  clients: [],
  serverHealth: { checked: false, tps: null, error: null },
  failures: []
};

function random() {
  state = (Math.imul(state, 1664525) + 1013904223) >>> 0;
  return state;
}

function encodeVarInt(value) {
  const bytes = [];
  let current = value >>> 0;
  while ((current & 0xFFFFFF80) !== 0) {
    bytes.push((current & 0x7F) | 0x80);
    current >>>= 7;
  }
  bytes.push(current & 0x7F);
  return Buffer.from(bytes);
}

function packetFrame(packetId, payload) {
  const packet = Buffer.concat([encodeVarInt(packetId), payload]);
  return Buffer.concat([encodeVarInt(packet.length), packet]);
}

function connect(username) {
  return new Promise((resolve, reject) => {
    const bot = mineflayer.createBot({ host, port, username, auth: "offline", version: false });
    const timer = setTimeout(() => {
      bot.quit("fuzz login timeout");
      reject(new Error(username + " did not spawn within 30 seconds"));
    }, 30_000);
    bot.once("spawn", () => {
      clearTimeout(timer);
      resolve(bot);
    });
    bot.once("error", error => {
      clearTimeout(timer);
      reject(error);
    });
    bot.once("kicked", reason => {
      clearTimeout(timer);
      reject(new Error(username + " kicked before spawn: " + String(reason)));
    });
  });
}

async function fuzzClient(index, bot) {
  const username = "VoltFuzz" + String(index).padStart(3, "0");
  const record = { username, connected: true, packetId: null, payloadBytes: 0, frameBytes: 0, sent: false, disconnected: false, disconnectReason: null, error: null };
  try {
    bot.on("kicked", reason => {
      record.disconnected = true;
      record.disconnectReason = String(reason);
    });
    bot.on("end", reason => {
      record.disconnected = true;
      record.disconnectReason ??= String(reason ?? "connection ended");
    });
    bot.on("error", error => { record.error = String(error?.message ?? error); });
    const packetId = packetIds[random() % packetIds.length];
    const payloadBytes = random() % 13;
    const payload = Buffer.alloc(payloadBytes);
    for (let i = 0; i < payload.length; i++) payload[i] = random() & 0xFF;
    const frame = packetFrame(packetId, payload);
    record.packetId = packetId;
    record.payloadBytes = payloadBytes;
    record.frameBytes = frame.length;
    const socket = bot._client?.socket;
    if (!socket || socket.destroyed) throw new Error("Mineflayer raw socket is unavailable");
    socket.write(frame);
    record.sent = true;
    // Keep every fuzzed socket alive for the same observation window so the
    // malformed frames reach the server concurrently before clients close.
    await new Promise(resolve => setTimeout(resolve, 500));
  } catch (error) {
    record.error = String(error?.stack ?? error);
  } finally {
    try { bot.quit("fuzz sample complete"); } catch {}
  }
  results.clients.push(record);
}

try {
  const bots = [];
  // Paper's normal connection throttle is intentionally left enabled. Pace
  // logins from the shared CI loopback address, then fuzz all live sockets
  // together so malformed frames are delivered concurrently.
  await new Promise(resolve => setTimeout(resolve, 4_250));
  for (let index = 0; index < results.requestedClients; index++) {
    const username = "VoltFuzz" + String(index).padStart(3, "0");
    try {
      bots.push(await connect(username));
    } catch (error) {
      results.failures.push(String(error?.stack ?? error));
    }
    if (index + 1 < results.requestedClients) {
      await new Promise(resolve => setTimeout(resolve, 4_250));
    }
  }
  await Promise.all(bots.map((bot, index) => fuzzClient(index, bot)));
  await new Promise(resolve => setTimeout(resolve, 750));
  const rcon = await Rcon.connect({ host: "127.0.0.1", port: rconPort, password: rconPassword });
  try {
    const tps = await rcon.send("tps");
    if (String(tps).startsWith("Error executing:")) {
      throw new Error("Paper rejected post-fuzz health query: " + tps);
    }
    results.serverHealth.tps = tps;
    results.serverHealth.checked = true;
  } finally {
    await rcon.end();
  }
} catch (error) {
  results.failures.push(String(error?.stack ?? error));
} finally {
  results.finishedAt = new Date().toISOString();
  results.sentPackets = results.clients.filter(client => client.sent).length;
  results.loginFailures = results.clients.filter(client => !client.connected).length;
  await writeFile("packet-fuzz-results.json", JSON.stringify(results, null, 2));
}

if (results.failures.length || !results.serverHealth.checked || results.sentPackets < 20) {
  process.exitCode = 1;
}
