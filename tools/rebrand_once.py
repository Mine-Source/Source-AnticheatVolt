from pathlib import Path
import subprocess

OLD = "Neg" + "ativity"
LOWER = OLD.lower()
URL = "https://api." + LOWER + ".fr/ip/"
REPLACEMENTS = [
    ("AnticheatVoltPlugin", "SourceAnticheatVoltPaper"),
    ("AnticheatVoltVelocity", "SourceAnticheatVoltVelocity"),
    ("Spigot" + OLD, "SpigotVolt"),
    ("Velocity" + OLD, "VelocityVolt"),
    ("V" + OLD + "Command", "VoltProxyCommand"),
    (OLD + "MessageMultiProxy", "VoltMessageMultiProxy"),
    (OLD + "MessagesManager", "VoltMessagesManager"),
    (OLD + "TranslationProviderFactory", "VoltTranslationProviderFactory"),
    (OLD + "DatabaseWarnProcessor", "VoltDatabaseWarnProcessor"),
    (OLD + "FileWarnProcessor", "VoltFileWarnProcessor"),
    (OLD + "PacketInListener", "VoltPacketInListener"),
    (OLD + "PacketOutListener", "VoltPacketOutListener"),
    (OLD + "AccountManager", "VoltAccountManager"),
    (OLD + "AccountStorage", "VoltAccountStorage"),
    (OLD + "ProofStorage", "VoltProofStorage"),
    (OLD + "BanProcessor", "VoltBanProcessor"),
    (OLD + "TpCommand", "VoltTpCommand"),
    (OLD + "Player", "VoltPlayer"),
    (OLD + "Account", "VoltAccount"),
    (OLD + "Object", "VoltObject"),
    (OLD + "Holder", "VoltHolder"),
    ("Redis" + OLD + "Message", "RedisVoltMessage"),
    (OLD + "Message", "VoltMessage"),
    (OLD + "Command", "VoltCommand"),
    (OLD, "SourceAnticheatVolt"),
    (OLD.upper(), "SOURCE_ANTICHEAT_VOLT"),
    (LOWER, "sourceanticheatvolt"),
]

def transform(value):
    for old, new in REPLACEMENTS:
        value = value.replace(old, new)
    return value.replace("events/sourceanticheatvolt/", "events/anticheat/")

def remove_inherited_vpn_provider(content):
    if URL not in content:
        return content
    start_marker = "private void lookupAndCache(String ip) {"
    start = content.find(start_marker)
    if start < 0:
        raise RuntimeError("Could not locate the audited VPN lookup method.")
    end = content.find("\n\t}", start)
    if end < 0:
        raise RuntimeError("Could not locate the end of the VPN lookup method.")
    end += len("\n\t}")
    replacement = (
        "private void lookupAndCache(String ip) {\n"
        "\t\t// No inherited third-party IP reputation service is bundled; "
        "lookups fail open until a provider is explicitly configured.\n"
        "\t\tAdapter.getAdapter().debug(com.sourcevolt.anticheatvolt.universal.logger.Debug.BEHAVIOR,\n"
        "\t\t\t\t\"VPN lookup skipped: no provider is configured.\");\n"
        "\t}"
    )
    content = content[:start] + replacement + content[end:]
    for item in (
        "import java.io.InputStream;\n",
        "import java.net.HttpURLConnection;\n",
        "import java.net.URL;\n",
        "import java.nio.charset.StandardCharsets;\n",
        "import com.sourcevolt.anticheatvolt.api.json.JSONObject;\n",
        "import com.sourcevolt.anticheatvolt.api.json.parser.JSONParser;\n",
        "import com.sourcevolt.anticheatvolt.api.json.parser.ParseException;\n",
    ):
        content = content.replace(item, "")
    if URL in content:
        raise RuntimeError("The inherited VPN endpoint remains after rewriting.")
    return content

paths = subprocess.check_output(["git", "ls-files", "-z"]).split(b"\0")
renames = []
for raw_path in paths:
    if not raw_path:
        continue
    path = Path(raw_path.decode("utf-8"))
    rel = path.as_posix()
    if rel == "NOTICE.md":
        continue
    try:
        raw = path.read_bytes()
        if b"\0" in raw:
            continue
        original = raw.decode("utf-8")
    except (FileNotFoundError, UnicodeDecodeError):
        continue

    content = remove_inherited_vpn_provider(original) if path.name == "VpnChecker.java" else original
    updated = transform(content)
    if "old SourceAnticheatVolt command aliases" in updated:
        updated = updated.replace(
            "- Standardized the Paper command namespace on /volt and /volt-*; removed the old SourceAnticheatVolt command aliases.",
            "- Standardized the Paper command namespace on /volt and /volt-*."
        )
    if updated != original:
        path.write_text(updated, encoding="utf-8", newline="")

    new_rel = transform(rel)
    if new_rel != rel:
        renames.append((path, Path(new_rel)))

for old_path, new_path in sorted(renames, key=lambda pair: len(pair[0].parts), reverse=True):
    if not old_path.exists():
        continue
    new_path.parent.mkdir(parents=True, exist_ok=True)
    if new_path.exists() and new_path != old_path:
        raise RuntimeError("Refusing to overwrite existing path: " + str(new_path))
    old_path.rename(new_path)

subprocess.run(["git", "add", "-A"], check=True)

for raw_path in subprocess.check_output(["git", "ls-files", "-z"]).split(b"\0"):
    if not raw_path:
        continue
    path = Path(raw_path.decode("utf-8"))
    if path.as_posix() == "NOTICE.md":
        continue
    if LOWER in path.as_posix().lower():
        raise RuntimeError("Legacy brand remains in path: " + str(path))
    try:
        raw = path.read_bytes()
        if b"\0" in raw:
            continue
        content = raw.decode("utf-8")
    except (FileNotFoundError, UnicodeDecodeError):
        continue
    if LOWER in content.lower():
        raise RuntimeError("Legacy brand remains in content: " + str(path))

print("Source-wide branding replacement and path renames completed.")
