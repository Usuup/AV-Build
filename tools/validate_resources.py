#!/usr/bin/env python3
"""Validate ArcaneVault's release resources and packaging metadata."""

from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path
from zipfile import BadZipFile


class ValidationError(Exception):
    pass


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValidationError(message)


def load_json(path: Path):
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        raise ValidationError(f"{path}: invalid or unreadable JSON: {exc}") from exc


def resource(root: Path, relative: str):
    path = root / relative
    require(path.is_file(), f"required resource is missing: {relative}")
    return load_json(path)


def validate_loot(root: Path, name: str, target: str) -> None:
    relative = f"data/arcanevault/penchant/loot_modification/{name}.json"
    data = resource(root, relative)
    require(data.get("targets") == [target], f"{relative}: unexpected loot target")
    pools = data.get("pools")
    require(isinstance(pools, list) and len(pools) == 1, f"{relative}: expected one pool")
    pool = pools[0]
    require(pool.get("rolls") == 1, f"{relative}: expected one roll")
    entries = pool.get("entries")
    require(isinstance(entries, list) and len(entries) == 2, f"{relative}: expected empty + book entries")
    empty, book = entries
    require(empty.get("type") == "minecraft:empty" and empty.get("weight") == 19,
            f"{relative}: empty entry must have weight 19")
    require(book.get("type") == "minecraft:item", f"{relative}: book entry must be an item")
    require(book.get("name") == "minecraft:book" and book.get("weight") == 1,
            f"{relative}: book entry must have weight 1")
    modifier = book.get("modifier")
    require(isinstance(modifier, dict) and modifier.get("type") == "minecraft:set_enchantments",
            f"{relative}: missing enchantment modifier")
    require(modifier.get("enchantments") == {f"arcanevault:{name}": 1},
            f"{relative}: expected only {name} level I")


def validate(root: Path) -> int:
    require(root.is_dir(), f"resource root does not exist: {root}")
    json_files = sorted(root.rglob("*.json"))
    require(bool(json_files), f"no JSON resources found under {root}")
    for path in json_files:
        load_json(path)

    metadata = resource(root, "fabric.mod.json")
    require(metadata.get("schemaVersion") == 1, "fabric.mod.json: schemaVersion must be 1")
    require(metadata.get("id") == "arcanevault", "fabric.mod.json: unexpected mod id")
    require(metadata.get("name") == "AV-test-uiux", "fabric.mod.json: unexpected test-build display name")
    require(metadata.get("description") == "TEST BUILD — AV-test-uiux. UI/UX layout and interaction testing only.",
            "fabric.mod.json: unexpected test-build description")
    require(metadata.get("license") == "All-Rights-Reserved", "fabric.mod.json: rights declaration changed")
    require("icon" not in metadata, "fabric.mod.json: custom icon must remain excluded from this build")
    require(metadata.get("authors") == ["Usuup"], "fabric.mod.json: author must be Usuup")
    depends = metadata.get("depends", {})
    require(depends.get("minecraft") == "26.3", "fabric.mod.json: Minecraft version mismatch")
    require(depends.get("java") == ">=25", "fabric.mod.json: Java requirement mismatch")
    require(depends.get("fabricloader") == ">=0.20.1", "fabric.mod.json: Fabric Loader requirement mismatch")
    require(depends.get("fabric-api") == "=0.167.0+26.3", "fabric.mod.json: Fabric API version mismatch")

    mixins = resource(root, "arcanevault.mixins.json")
    mixin_names = mixins.get("mixins", [])
    require("EnchantmentSupportedItemMixin" in mixin_names, "mixin config: required enchantment mixin missing")
    forbidden_mixins = {"AnvilMenuMixin"}
    require(not (forbidden_mixins & set(mixin_names)), "mixin config: excluded private prototype mixin was included")
    client_mixins = set(mixins.get("client", []))
    require(client_mixins == {"AbstractContainerScreenAccessor"},
            "mixin config: expected only the client-side Inventory panel accessor")

    validate_loot(root, "tailwind", "minecraft:chests/trial_chambers/reward_rare")
    validate_loot(root, "thermal_glide", "minecraft:chests/nether_bridge")

    for name in ("leyline", "preservation", "quarry", "tailwind", "thermal_glide"):
        resource(root, f"data/arcanevault/enchantment/{name}.json")
    for name in ("quarry", "tailwind", "thermal_glide"):
        resource(root, f"data/arcanevault/penchant/definition/{name}.json")

    supported = resource(root, "data/arcanevault/tags/item/leyline_supported.json")
    values = supported.get("values", [])
    require("#minecraft:axes" in values and "#minecraft:swords" in values,
            "Leyline supported-item tag must include axes and swords")
    thermal = resource(root, "data/arcanevault/tags/block/thermal_sources.json")
    require(isinstance(thermal.get("values"), list) and thermal["values"],
            "thermal source tag must not be empty")

    language = resource(root, "assets/arcanevault/lang/en_us.json")
    for name in ("leyline", "preservation", "quarry", "tailwind", "thermal_glide"):
        key = f"enchantment.arcanevault.{name}"
        require(isinstance(language.get(key), str) and language[key].strip(),
                f"language file is missing {key}")

    for path in json_files:
        content = path.read_text(encoding="utf-8").lower()
        require("arcanevault:gambler" not in content, f"{path}: retired Gambler reference found")
        require("enchantment.arcanevault.gambler" not in content, f"{path}: retired Gambler translation found")

    # When run against the source tree, also check the Java-side trader chance.
    project_root = root.parents[2] if len(root.parents) >= 3 else root
    trader_source = project_root / "src/main/java/com/usuup/arcanevault/TailwindTraderTrades.java"
    if trader_source.is_file():
        source = trader_source.read_text(encoding="utf-8")
        require("OFFER_CHANCE = 0.07F" in source, "Tailwind trader offer chance must remain 7%")
        require("ArcaneVaultBuildProfile" not in source, "private build-profile dependency remains")

    return len(json_files)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", type=Path, default=Path("src/main/resources"))
    args = parser.parse_args()
    try:
        count = validate(args.root.resolve())
        print(f"Validated {count} JSON resources, release loot weights, enchantment metadata, tags, and translations.")
        return 0
    except ValidationError as exc:
        print(f"RESOURCE VALIDATION FAILED: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
