"""Generate Inno Setup's hash-checked download entries from the release lock."""
import json
from pathlib import Path

root = Path(__file__).resolve().parent
entries = []
for item in json.loads((root / "windows-lock.json").read_text()):
    target = "runtime" if item["name"] == "Python" else "packages"
    entries.append(
        f'Source: "{item["url"]}"; DestName: "{item["name"]}.zip"; '
        f'DestDir: "{{app}}\\{target}"; ExternalSize: {item["size"]}; '
        f'Hash: "{item["sha256"]}"; Flags: external download extractarchive recursesubdirs ignoreversion'
    )
(root / "runtime-files.iss").write_text("\n".join(entries) + "\n")
