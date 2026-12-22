#!/usr/bin/env python3
"""Prepare ArcaneVault loot and runtime resources for a selected build profile."""

from __future__ import annotations

import argparse
import json
from pathlib import Path
from typing import Any


PROFILE_CHANCES = {"test-100": 1.0, "release": 0.50}
MAGNETISM_DROP_CHANCES = {"test-100": 1.0, "release": 0.30}
LOOT_FILES = ("tailwind.json", "thermal_glide.json")


def load_json(path: Path) -> dict[str, Any]:
    with path.open("r", encoding="utf-8") as handle:
        data = json.load(handle)
    if not isinstance(data, dict):
        raise ValueError(f"{path}: expected a JSON object")
    return data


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
    if profile == "test-100":
        book["weight"] = 1
        pool["entries"] = [book]
    else:
        if path.name == "tailwind.json":
            empty_weight, book_weight = 1, 1
        elif path.name == "thermal_glide.json":
            empty_weight, book_weight = 11, 9
        else:
            raise ValueError(f"{path}: no approved release weights are configured")
        book["weight"] = book_weight
        pool["entries"] = [
            {"type": "minecraft:empty", "weight": empty_weight},
            book,
        ]
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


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

    chance = PROFILE_CHANCES[args.profile]
    metadata = root / "arcanevault-build.properties"
    magnetism_chance = MAGNETISM_DROP_CHANCES[args.profile]
    metadata.write_text(
        f"profile={args.profile}\ntailwind_trader_offer_chance={chance:.2f}\n"
        f"magnetism_crimson_crystal_drop_chance={magnetism_chance:.2f}\n"
        f"magnetism_azure_crystal_drop_chance={magnetism_chance:.2f}\n",
        encoding="utf-8",
    )
    print(f"Configured profile={args.profile} under {root}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
