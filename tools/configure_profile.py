#!/usr/bin/env python3
"""Prepare ArcaneVault loot, runtime resources, and display name for a build profile."""

from __future__ import annotations

import argparse
import json
from pathlib import Path
from typing import Any


PROFILE_CHANCES = {"test-100": 1.0, "release": 0.07}
PROFILE_NAMES = {
    "test-100": "AV-test-Wellspring-RightClick-Paginated",
    "release": "ArcaneVault",
}
LOOT_FILES = ("tailwind.json", "thermal_glide.json")


def load_json(path: Path) -> dict[str, Any]:
    with path.open("r", encoding="utf-8") as handle:
        data = json.load(handle)
    if not isinstance(data, dict):
        raise ValueError(f"{path}: expected a JSON object")
    return data


def write_json(path: Path, data: dict[str, Any]) -> None:
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def configure_loot(path: Path, profile: str) -> None:
    data = load_json(path)
    pools = data.get("pools")
    if not isinstance(pools, list) or len(pools) != 1 or not isinstance(pools[0], dict):
        raise ValueError(f"{path}: expected exactly one loot-modification pool")

    pool = pools[0]
    entries = pool.get("entries")
    if not isinstance(entries, list):
        raise ValueError(f"{path}: expected entries array")

    books = [
        entry for entry in entries
        if isinstance(entry, dict)
        and entry.get("type") == "minecraft:item"
        and entry.get("name") == "minecraft:book"
    ]
    if len(books) != 1:
        raise ValueError(f"{path}: expected exactly one enchanted-book entry")

    book = dict(books[0])
    book["weight"] = 1
    pool["entries"] = (
        [book] if profile == "test-100"
        else [{"type": "minecraft:empty", "weight": 19}, book]
    )
    write_json(path, data)


def configure_mod_name(root: Path, profile: str) -> None:
    metadata = root / "fabric.mod.json"
    data = load_json(metadata)
    data["name"] = PROFILE_NAMES[profile]
    write_json(metadata, data)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", type=Path, default=Path("src/main/resources"))
    parser.add_argument("--profile", choices=("test-100", "release"), required=True)
    args = parser.parse_args()

    root = args.root.resolve()
    if not root.is_dir():
        raise SystemExit(f"Resource root does not exist: {root}")

    for filename in LOOT_FILES:
        target = root / "data" / "arcanevault" / "penchant" / "loot_modification" / filename
        configure_loot(target, args.profile)

    configure_mod_name(root, args.profile)

    chance = PROFILE_CHANCES[args.profile]
    build_metadata = root / "arcanevault-build.properties"
    build_metadata.write_text(
        f"profile={args.profile}\ntailwind_trader_offer_chance={chance:.2f}\n",
        encoding="utf-8",
    )
    print(f"Configured profile={args.profile}, name={PROFILE_NAMES[args.profile]} under {root}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
