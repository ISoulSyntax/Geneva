"""Fetch exact compile-only mod inputs for a clean checkout. No tokens needed."""
import hashlib
import json
from pathlib import Path
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parents[1]


def prepare(root=ROOT):
    rows = json.loads((root / "gradle/ci-mods.json").read_text(encoding="utf-8"))
    dest = root / "run/client/mods"
    dest.mkdir(parents=True, exist_ok=True)
    for row in rows:
        name = row["filename"]
        if Path(name).name != name or not row["url"].startswith("https://cdn.modrinth.com/data/"):
            raise ValueError("Invalid locked dependency path or URL")
        target = dest / name
        if target.exists():
            if hashlib.sha512(target.read_bytes()).hexdigest() != row["sha512"]:
                raise ValueError(f"{name}: existing file differs from lock; refusing to overwrite")
            print(f"Verified {name}")
            continue
        request = Request(row["url"], headers={"User-Agent": "ISoulSyntax/Geneva-CI"})
        with urlopen(request, timeout=120) as response:
            data = response.read()
        if hashlib.sha512(data).hexdigest() != row["sha512"]:
            raise ValueError(f"{name}: SHA-512 mismatch")
        with target.open("xb") as stream:
            stream.write(data)
        print(f"Downloaded and verified {name}")


if __name__ == "__main__":
    prepare()
