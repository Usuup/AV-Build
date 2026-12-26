#!/usr/bin/env python3
"""Validate ArcaneVault's Minecraft 26.3 and Penchant 0.6.2 data resources.

This is a project-specific structural validator. It complements (but does not
replace) Minecraft's runtime registry codecs and an in-game startup test.
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path
from typing import Any


ELYTRA_ENCHANTMENTS = {
    "tailwind": [
        "minecraft:chests/trial_chambers/reward",
        "minecraft:chests/trial_chambers/reward_unique",
        "minecraft:chests/trial_chambers/reward_ominous",
    ],
    "thermal_glide": ["minecraft:chests/nether_bridge"],
}
NEW_ENCHANTMENT_LOOT = {
    "glowcap": (["minecraft:chests/abandoned_mineshaft", "minecraft:chests/simple_dungeon"], 1, 1),
    "echolocator": (["minecraft:chests/ancient_city"], 9, 11),
    "bastion": (["minecraft:chests/bastion_treasure"], 1, 9),
}
QUARRY_ENCHANTMENT = "quarry"
PRESERVATION_ENCHANTMENT = "preservation"
LEYLINE_ENCHANTMENT = "leyline"
OATHSTRIKE_ENCHANTMENT = "oathstrike"
OATHVOLLEY_ENCHANTMENT = "oathvolley"
ALL_ENCHANTMENTS = {*ELYTRA_ENCHANTMENTS, QUARRY_ENCHANTMENT, PRESERVATION_ENCHANTMENT, LEYLINE_ENCHANTMENT, OATHSTRIKE_ENCHANTMENT, OATHVOLLEY_ENCHANTMENT, 'glowcap', 'echolocator', 'bastion'}
EXPECTED_UNIQUE = {f"arcanevault:{name}" for name in ELYTRA_ENCHANTMENTS} | {
    "arcanevault:leyline"
}
EXPECTED_NO_LEVELING = {f"arcanevault:{name}" for name in ELYTRA_ENCHANTMENTS} | {
    "arcanevault:leyline",
    "arcanevault:oathstrike",
}
EXPECTED_DISABLED = {"arcanevault:oathstrike"}
EXPECTED_COMMON = {"arcanevault:quarry", "arcanevault:preservation"}
EXPECTED_UNCOMMON: set[str] = set()
DEFAULT_LEYLINE_ITEMS = {
    "#minecraft:enchantable/armor",
    "#minecraft:pickaxes",
    "#minecraft:shovels",
    "#minecraft:hoes",
    "#minecraft:axes",
    "#minecraft:swords",
    "minecraft:elytra",
    "minecraft:brush",
    "minecraft:shears",
    "minecraft:fishing_rod",
    "minecraft:flint_and_steel",
    "minecraft:carrot_on_a_stick",
    "minecraft:warped_fungus_on_a_stick",
}
EXPECTED_THERMAL_SOURCES = {
    "minecraft:lava",
    "minecraft:fire",
    "minecraft:soul_fire",
    "minecraft:magma_block",
}
RESOURCE_ID = re.compile(r"^[a-z0-9_.-]+:[a-z0-9/._-]+$")


class ValidationError(Exception):
    pass


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValidationError(message)


def load_json(path: Path) -> Any:
    try:
        with path.open("r", encoding="utf-8") as handle:
            return json.load(handle)
    except (OSError, json.JSONDecodeError) as error:
        raise ValidationError(f"{path}: invalid or unreadable JSON: {error}") from error


def require_object(value: Any, where: str) -> dict[str, Any]:
    require(isinstance(value, dict), f"{where}: expected JSON object")
    return value



def require_component_array(value: Any, where: str) -> str:
    """Validate a Minecraft JSON Text Component array and return its plain text."""
    require(isinstance(value, list) and bool(value), f"{where}: expected a non-empty Text Component array")
    parts: list[str] = []
    for index, raw in enumerate(value):
        component = require_object(raw, f"{where}[{index}]")
        require(isinstance(component.get("text"), str),
                f"{where}[{index}]: expected a text component")
        color = component.get("color")
        require(isinstance(color, str) and re.fullmatch(r"#[0-9A-Fa-f]{6}", color) is not None,
                f"{where}[{index}]: expected a six-digit hex text color")
        for style in ("bold", "italic"):
            if style in component:
                require(isinstance(component[style], bool),
                        f"{where}[{index}].{style}: expected a boolean")
        parts.append(component["text"])
    return "".join(parts)

def require_non_negative_int(value: Any, where: str) -> None:
    require(
        isinstance(value, int) and not isinstance(value, bool) and value >= 0,
        f"{where}: expected a non-negative integer",
    )


def require_resource_id(value: Any, where: str) -> str:
    require(
        isinstance(value, str) and RESOURCE_ID.fullmatch(value) is not None,
        f"{where}: expected a namespaced resource identifier, got {value!r}",
    )
    return value


def validate_cost(value: Any, where: str) -> None:
    cost = require_object(value, where)
    expected = {"base", "per_level_above_first"}
    require(
        set(cost) == expected,
        f"{where}: expected exactly {sorted(expected)}; found {sorted(cost)}",
    )
    require_non_negative_int(cost["base"], f"{where}.base")
    require_non_negative_int(
        cost["per_level_above_first"],
        f"{where}.per_level_above_first",
    )


def validate_native_enchantment(root: Path, name: str) -> None:
    path = root / "data" / "arcanevault" / "enchantment" / f"{name}.json"
    data = require_object(load_json(path), str(path))

    required = {
        "description",
        "supported_items",
        "primary_items",
        "weight",
        "max_level",
        "min_cost",
        "max_cost",
        "anvil_cost",
        "slots",
        "effects",
    }
    missing = required - set(data)
    require(not missing, f"{path}: missing keys {sorted(missing)}")

    description = require_object(data["description"], f"{path}.description")
    require(
        description.get("translate") == f"enchantment.arcanevault.{name}",
        f"{path}: unexpected enchantment translation key",
    )
    require_resource_id(data["supported_items"], f"{path}.supported_items")
    require_resource_id(data["primary_items"], f"{path}.primary_items")
    require(data["supported_items"] == "minecraft:elytra", f"{path}: must support Elytra only")
    require(data["primary_items"] == "minecraft:elytra", f"{path}: primary item must be Elytra")

    for field in ("weight", "max_level", "anvil_cost"):
        require_non_negative_int(data[field], f"{path}.{field}")
    require(data["weight"] > 0, f"{path}.weight: must be greater than zero")
    require(data["max_level"] == 1, f"{path}.max_level: prototype enchantment must remain Level I")

    validate_cost(data["min_cost"], f"{path}.min_cost")
    validate_cost(data["max_cost"], f"{path}.max_cost")
    require(
        data["max_cost"]["base"] >= data["min_cost"]["base"],
        f"{path}: max_cost.base must not be less than min_cost.base",
    )

    require(
        isinstance(data["slots"], list)
        and data["slots"]
        and all(isinstance(slot, str) for slot in data["slots"]),
        f"{path}.slots: expected a non-empty string array",
    )
    require("chest" in data["slots"], f"{path}.slots: Elytra enchantment must include chest")
    require_object(data["effects"], f"{path}.effects")


def validate_penchant_definition(root: Path, name: str) -> None:
    path = root / "data" / "arcanevault" / "penchant" / "definition" / f"{name}.json"
    data = require_object(load_json(path), str(path))

    expected = {"experience_cost", "book_requirement", "progress_cost_factor"}
    require(
        set(data) == expected,
        f"{path}: expected exactly {sorted(expected)}; found {sorted(data)}",
    )
    require_non_negative_int(data["experience_cost"], f"{path}.experience_cost")
    require_non_negative_int(data["book_requirement"], f"{path}.book_requirement")
    validate_cost(data["progress_cost_factor"], f"{path}.progress_cost_factor")


def validate_loot_modification(
    root: Path, name: str, expected_targets: list[str], profile: str
) -> None:
    path = root / "data" / "arcanevault" / "penchant" / "loot_modification" / f"{name}.json"
    data = require_object(load_json(path), str(path))

    targets = data.get("targets")
    require(isinstance(targets, list) and targets, f"{path}.targets: expected a non-empty array")
    for index, target in enumerate(targets):
        require_resource_id(target, f"{path}.targets[{index}]")
    require(targets == expected_targets, f"{path}.targets: expected {expected_targets}")

    pools = data.get("pools")
    require(isinstance(pools, list) and len(pools) == 1, f"{path}.pools: expected one appended pool")
    pool = require_object(pools[0], f"{path}.pools[0]")
    require(pool.get("rolls") == 1, f"{path}: expected exactly one loot roll")
    entries = pool.get("entries")
    require(isinstance(entries, list), f"{path}: entries must be an array")

    if profile in ("release", "approved"):
        require(len(entries) == 2, f"{path}: expected empty + enchanted book entries")
        empty = require_object(entries[0], f"{path}.entries[0]")
        expected_empty, expected_book = {"tailwind": (1, 1), "thermal_glide": (11, 9), "glowcap": (1, 1), "echolocator": (9, 11), "bastion": (1, 9)}[name]
        require(empty.get("type") == "minecraft:empty" and empty.get("weight") == expected_empty,
                f"{path}: approved empty entry must have weight {expected_empty}")
        book = require_object(entries[1], f"{path}.entries[1]")
    elif profile == "test-100":
        require(len(entries) == 1, f"{path}: test profile must have only a guaranteed book entry")
        book = require_object(entries[0], f"{path}.entries[0]")
    else:
        raise ValidationError(f"Unsupported loot profile: {profile}")

    require(book.get("type") == "minecraft:item", f"{path}: book entry must be an item")
    require(book.get("name") == "minecraft:book" and book.get("weight") == (1 if profile == "test-100" else expected_book),
            f"{path}: enchanted-book entry must be minecraft:book with weight 1")

    modifier = require_object(book.get("modifier"), f"{path}.entries[0].modifier")
    require(modifier.get("type") == "minecraft:set_enchantments",
            f"{path}: book entry must use minecraft:set_enchantments")
    enchantments = require_object(modifier.get("enchantments"), f"{path}.entries[0].modifier.enchantments")
    require(enchantments == {f"arcanevault:{name}": 1},
            f"{path}: expected only arcanevault:{name} at level I")


def tag_values(path: Path) -> set[str]:
    data = require_object(load_json(path), str(path))
    values = data.get("values")
    require(isinstance(values, list), f"{path}.values: expected an array")
    identifiers: set[str] = set()
    for index, value in enumerate(values):
        if isinstance(value, str):
            identifier = require_resource_id(value, f"{path}.values[{index}]")
        else:
            entry = require_object(value, f"{path}.values[{index}]")
            identifier = require_resource_id(entry.get("id"), f"{path}.values[{index}].id")
            if "required" in entry:
                require(isinstance(entry["required"], bool),
                        f"{path}.values[{index}].required: expected boolean")
        identifiers.add(identifier)
    return identifiers


def validate_quarry_enchantment(root: Path) -> None:
    path = root / "data" / "arcanevault" / "enchantment" / "quarry.json"
    data = require_object(load_json(path), str(path))

    required = {
        "description", "supported_items", "primary_items", "weight",
        "max_level", "min_cost", "max_cost", "anvil_cost", "slots", "effects",
    }
    missing = required - set(data)
    require(not missing, f"{path}: missing keys {sorted(missing)}")

    description = require_object(data["description"], f"{path}.description")
    require(description.get("translate") == "enchantment.arcanevault.quarry",
            f"{path}: unexpected enchantment translation key")
    require(data["supported_items"] == "#minecraft:enchantable/mining",
            f"{path}: must support the vanilla mining-enchantable item tag")
    require(data["primary_items"] == "#minecraft:enchantable/mining",
            f"{path}: primary item tag must match supported mining items")

    for field in ("weight", "max_level", "anvil_cost"):
        require_non_negative_int(data[field], f"{path}.{field}")
    require(data["weight"] > 0, f"{path}.weight: must be greater than zero")
    require(data["max_level"] == 3, f"{path}.max_level: Quarry must remain Level III")
    validate_cost(data["min_cost"], f"{path}.min_cost")
    validate_cost(data["max_cost"], f"{path}.max_cost")
    require(data["max_cost"]["base"] >= data["min_cost"]["base"],
            f"{path}: max_cost.base must not be less than min_cost.base")
    require(isinstance(data["slots"], list) and "mainhand" in data["slots"],
            f"{path}.slots: Quarry must include mainhand")
    require_object(data["effects"], f"{path}.effects")


def validate_preservation_enchantment(root: Path) -> None:
    """Validate the Level V Shield-only Preservation definition."""
    path = root / "data" / "arcanevault" / "enchantment" / f"{PRESERVATION_ENCHANTMENT}.json"
    data = require_object(load_json(path), str(path))

    required = {
        "description", "supported_items", "primary_items", "weight",
        "max_level", "min_cost", "max_cost", "anvil_cost", "slots", "effects",
    }
    missing = required - set(data)
    require(not missing, f"{path}: missing keys {sorted(missing)}")

    description = require_object(data["description"], f"{path}.description")
    require(description.get("translate") == "enchantment.arcanevault.preservation",
            f"{path}: unexpected enchantment translation key")
    require(data["supported_items"] == "minecraft:shield",
            f"{path}: Preservation must support Shield only")
    require(data["primary_items"] == "minecraft:shield",
            f"{path}: Preservation must target Shields directly for Penchant table enchanting")

    for field in ("weight", "max_level", "anvil_cost"):
        require_non_negative_int(data[field], f"{path}.{field}")
    require(data["weight"] > 0, f"{path}.weight: must be greater than zero")
    require(data["max_level"] == 5, f"{path}.max_level: Preservation must remain Level V")

    validate_cost(data["min_cost"], f"{path}.min_cost")
    validate_cost(data["max_cost"], f"{path}.max_cost")
    require(data["max_cost"]["base"] >= data["min_cost"]["base"],
            f"{path}: max_cost.base must not be less than min_cost.base")
    require(isinstance(data["slots"], list) and "offhand" in data["slots"],
            f"{path}.slots: Shield placeholder must include offhand")
    effects = require_object(data["effects"], f"{path}.effects")
    require(not effects, f"{path}.effects: runtime effects are handled by the server-side block event")




def validate_leyline_enchantment(root: Path) -> None:
    path = root / "data" / "arcanevault" / "enchantment" / "leyline.json"
    data = require_object(load_json(path), str(path))
    description = require_object(data.get("description"), f"{path}.description")
    require(description.get("translate") == "enchantment.arcanevault.leyline",
            f"{path}: unexpected Leyline translation key")
    require(data.get("supported_items") == "#minecraft:enchantable/durability",
            f"{path}: Leyline must use the vanilla durability enchantable tag")
    require(data.get("primary_items") == [],
            f"{path}: Leyline must not enter vanilla enchanting as a default option")
    require(data.get("max_level") == 1, f"{path}: Leyline must remain Level I")
    for field in ("weight", "max_level", "anvil_cost"):
        require_non_negative_int(data[field], f"{path}.{field}")
    require(data["weight"] > 0, f"{path}.weight: must be greater than zero")
    validate_cost(data["min_cost"], f"{path}.min_cost")
    validate_cost(data["max_cost"], f"{path}.max_cost")
    require(data["max_cost"]["base"] >= data["min_cost"]["base"],
            f"{path}: max_cost.base must not be less than min_cost.base")
    require(data.get("slots") == ["any"], f"{path}.slots: expected any equipment slot")
    require_object(data.get("effects"), f"{path}.effects")

    tag_path = root / "data" / "arcanevault" / "tags" / "item" / "leyline_supported.json"
    tag = require_object(load_json(tag_path), str(tag_path))
    values = tag.get("values")
    require(isinstance(values, list) and set(values) == DEFAULT_LEYLINE_ITEMS,
            f"{tag_path}: default starter items must match the configured bootstrap set")
    require(len(values) == len(DEFAULT_LEYLINE_ITEMS),
            f"{tag_path}: duplicate supported-item entries are not allowed")



def validate_oathstrike_enchantment(root: Path) -> None:
    """Validate Oathstrike's native Sword enchantment definition."""
    path = root / "data" / "arcanevault" / "enchantment" / "oathstrike.json"
    data = require_object(load_json(path), str(path))
    description = require_object(data.get("description"), f"{path}.description")
    require(description.get("translate") == "enchantment.arcanevault.oathstrike",
            f"{path}: unexpected Oathstrike translation key")
    swords = [
        "minecraft:wooden_sword",
        "minecraft:stone_sword",
        "minecraft:iron_sword",
        "minecraft:golden_sword",
        "minecraft:diamond_sword",
        "minecraft:netherite_sword",
    ]
    require(data.get("supported_items") == swords,
            f"{path}: Oathstrike must support vanilla Swords only")
    require(data.get("primary_items") == swords,
            f"{path}: Oathstrike primary items must match supported Swords")
    for field in ("weight", "max_level", "anvil_cost"):
        require_non_negative_int(data.get(field), f"{path}.{field}")
    require(data["weight"] > 0, f"{path}.weight: must be greater than zero")
    require(data["max_level"] == 5,
            f"{path}.max_level: Stage 2 Oathstrike must remain capped at Level V")
    validate_cost(data.get("min_cost"), f"{path}.min_cost")
    validate_cost(data.get("max_cost"), f"{path}.max_cost")
    require(data["max_cost"]["base"] >= data["min_cost"]["base"],
            f"{path}: max_cost.base must not be less than min_cost.base")
    require(isinstance(data.get("slots"), list) and "mainhand" in data["slots"],
            f"{path}.slots: Oathstrike must include mainhand")
    require_object(data.get("effects"), f"{path}.effects")


def validate_oathvolley_enchantment(root: Path) -> None:
    """Validate Oathvolley's native crossbow enchantment definition."""
    path = root / "data" / "arcanevault" / "enchantment" / "oathvolley.json"
    data = require_object(load_json(path), str(path))
    description = require_object(data.get("description"), f"{path}.description")
    require(description.get("translate") == "enchantment.arcanevault.oathvolley", f"{path}: unexpected translation key")
    require(data.get("supported_items") == "#minecraft:enchantable/crossbow", f"{path}: Oathvolley must support crossbows only")
    require(data.get("primary_items") == "#minecraft:enchantable/crossbow", f"{path}: Oathvolley primary items must match supported crossbows")
    require(data.get("max_level") == 3, f"{path}: Oathvolley must be Level III")
    for field in ("weight", "max_level", "anvil_cost"):
        require_non_negative_int(data.get(field), f"{path}.{field}")
    require(data["weight"] > 0, f"{path}.weight: must be greater than zero")
    validate_cost(data.get("min_cost"), f"{path}.min_cost")
    validate_cost(data.get("max_cost"), f"{path}.max_cost")
    require(data["max_cost"]["base"] >= data["min_cost"]["base"], f"{path}: max_cost.base must not be less than min_cost.base")
    require(data.get("slots") == ["mainhand"], f"{path}.slots: Oathvolley must include mainhand")
    require_object(data.get("effects"), f"{path}.effects")


def validate_oathstrike_sounds(root: Path) -> None:
    """Validate the custom Parry sound event and its packaged OGG asset."""
    sounds_path = root / "assets" / "arcanevault" / "sounds.json"
    sounds = require_object(load_json(sounds_path), str(sounds_path))
    event = require_object(sounds.get("enchantment.oathstrike.parry"),
                           f"{sounds_path}.enchantment.oathstrike.parry")
    entries = event.get("sounds")
    require(isinstance(entries, list) and len(entries) == 1,
            f"{sounds_path}: Parry must define exactly one sound entry")
    entry = entries[0]
    if isinstance(entry, str):
        sound_name = entry
    else:
        entry = require_object(entry, f"{sounds_path}.enchantment.oathstrike.parry.sounds[0]")
        sound_name = entry.get("name")
    require(sound_name == "arcanevault:enchantment/oathstrike/parry",
            f"{sounds_path}: Parry sound resource path is incorrect")
    ogg_path = root / "assets" / "arcanevault" / "sounds" / "enchantment" / "oathstrike" / "parry.ogg"
    require(ogg_path.is_file() and ogg_path.stat().st_size > 0,
            f"{ogg_path}: Parry OGG asset is missing or empty")



def validate_2_9_enchantments(root: Path) -> None:
    """Validate the three single-level vanilla-style enchantments added in 2.9.0."""
    expected = {
        "glowcap": ("head_armor", "head", 8, 1),
        "echolocator": ("head_armor", "head", 2, 1),
        "bastion": ("chest_armor", "chest", 3, 5),
    }
    require(not (root / "data" / "arcanevault" / "enchantment" / "magnetism.json").exists(),
            "Magnetism must remain a Talent, not a registered enchantment")
    for name, (item_tag, slot, weight, max_level) in expected.items():
        path = root / "data" / "arcanevault" / "enchantment" / f"{name}.json"
        data = require_object(load_json(path), str(path))
        require(data.get("supported_items") == f"#minecraft:enchantable/{item_tag}",
                f"{path}: unsupported item tag")
        require(data.get("primary_items") == f"#minecraft:enchantable/{item_tag}",
                f"{path}: primary item tag must match supported items")
        require(data.get("max_level") == max_level and data.get("slots") == [slot],
                f"{path}: expected a level-{max_level} {slot}-slot enchantment")
        if name == "bastion":
            require(data.get("exclusive_set") == "minecraft:protection",
                    f"{path}: Bastion must be mutually exclusive with Protection")
        require(data.get("weight") == weight and data.get("effects") == {},
                f"{path}: rarity weight or data-driven effects changed unexpectedly")



def validate_tags(root: Path) -> None:
    common_path = root / "data" / "penchant" / "tags" / "enchantment" / "common.json"
    uncommon_path = root / "data" / "penchant" / "tags" / "enchantment" / "uncommon.json"
    unique_path = root / "data" / "penchant" / "tags" / "enchantment" / "unique.json"
    no_leveling_path = root / "data" / "penchant" / "tags" / "enchantment" / "no_leveling.json"
    disabled_path = root / "data" / "penchant" / "tags" / "enchantment" / "disabled.json"
    loot_books_path = root / "data" / "penchant" / "tags" / "enchantment" / "on_random_loot_books.json"
    treasure_path = root / "data" / "minecraft" / "tags" / "enchantment" / "treasure.json"
    thermal_path = root / "data" / "arcanevault" / "tags" / "block" / "thermal_sources.json"
    enchanting_table_path = root / "data" / "minecraft" / "tags" / "enchantment" / "in_enchanting_table.json"
    book_required_path = root / "data" / "penchant" / "tags" / "enchantment" / "book_required.json"

    require(tag_values(common_path) == EXPECTED_COMMON,
            f"{common_path}: Quarry and Preservation must be direct Penchant Common table entries")
    require(tag_values(uncommon_path) == EXPECTED_UNCOMMON,
            f"{uncommon_path}: Preservation must not remain in the book-only Uncommon pool")
    require(tag_values(enchanting_table_path) == {"arcanevault:quarry", "arcanevault:preservation", "arcanevault:glowcap", "arcanevault:echolocator", "arcanevault:bastion"},
            f"{enchanting_table_path}: Preservation must be directly eligible for enchanting tables")
    if book_required_path.exists():
        require("arcanevault:preservation" not in tag_values(book_required_path),
                f"{book_required_path}: Preservation must not require a physical Enchanted Book")
    require(tag_values(unique_path) == EXPECTED_UNIQUE,
            f"{unique_path}: Unique Penchant entries do not match the approved set")
    require(tag_values(no_leveling_path) == EXPECTED_NO_LEVELING,
            f"{no_leveling_path}: Penchant no-leveling entries do not match the approved set")
    require(tag_values(disabled_path) == EXPECTED_DISABLED,
            f"{disabled_path}: only Oathstrike must be hidden from the Penchant menu")
    require(tag_values(loot_books_path) == {
                "arcanevault:thermal_glide", "arcanevault:tailwind", "arcanevault:leyline",
                "arcanevault:glowcap", "arcanevault:echolocator", "arcanevault:bastion"
            },
            f"{loot_books_path}: bookshelf keys must include Thermal Glide, Tailwind and Leyline")
    non_treasure_path = root / "data" / "minecraft" / "tags" / "enchantment" / "non_treasure.json"
    require({"arcanevault:glowcap", "arcanevault:echolocator", "arcanevault:bastion"} <= tag_values(non_treasure_path),
            f"{non_treasure_path}: new utility/armor enchantments must remain non-treasure")

    require(tag_values(treasure_path) == EXPECTED_UNIQUE,
            f"{treasure_path}: treasure enchantments must match the approved Unique set")
    require(tag_values(thermal_path) == EXPECTED_THERMAL_SOURCES,
            f"{thermal_path}: thermal source block list changed unexpectedly")


def validate_language(root: Path) -> None:
    path = root / "assets" / "arcanevault" / "lang" / "en_us.json"
    data = require_object(load_json(path), str(path))
    for name in ALL_ENCHANTMENTS:
        key = f"enchantment.arcanevault.{name}"
        require(isinstance(data.get(key), str) and data[key].strip(),
                f"{path}: missing non-empty translation for {key}")
    required_leyline_flex_messages = {
        "message.arcanevault.leyline.flex.list",
        "message.arcanevault.leyline.flex.added",
        "message.arcanevault.leyline.flex.removed",
        "message.arcanevault.leyline.flex.reloaded",
        "message.arcanevault.leyline.flex.invalid_item",
        "message.arcanevault.leyline.flex.already_added",
        "message.arcanevault.leyline.flex.not_present",
    }
    require(
        all(isinstance(data.get(key), str) and data[key].strip()
            for key in required_leyline_flex_messages),
        f"{path}: missing Leyline item-flex command translations",
    )
    require(all(isinstance(key, str) and isinstance(value, str) for key, value in data.items()),
            f"{path}: language file must map string keys to string values")
    id_path = root / "assets" / "arcanevault" / "lang" / "id_id.json"
    id_data = require_object(load_json(id_path), str(id_path))
    required_items = {
        "item.arcanevault.wellspring_vessel", "item.arcanevault.damaged_heirloom",
        "item.arcanevault.oathkeepers_heirloom", "item.arcanevault.oathkeepers_sigil",
        "item.arcanevault.crimson_crystal", "item.arcanevault.azure_crystal", "item.arcanevault.crimson_pole", "item.arcanevault.azure_pole", "item.arcanevault.magnet",
    }
    required_lore = {
        f"lore.arcanevault.{item}.{line}"
        for item in ("wellspring_vessel", "damaged_heirloom", "oathkeepers_heirloom", "oathkeepers_sigil")
        for line in (1, 2, 3)
    }
    required_custom_text = required_items | required_lore
    require(all(isinstance(data.get(key), str) and data[key].strip() for key in required_custom_text),
            f"{path}: missing English custom-item names or lore")
    require(all(isinstance(id_data.get(key), str) and id_data[key].strip() for key in required_custom_text),
            f"{id_path}: missing Indonesian custom-item names or lore")


def validate_build_profile(root: Path, profile: str) -> None:
    path = root / "arcanevault-build.properties"
    require(path.is_file(), f"{path}: missing embedded build-profile metadata")
    properties: dict[str, str] = {}
    try:
        for raw in path.read_text(encoding="utf-8").splitlines():
            line = raw.strip()
            if not line or line.startswith("#") or line.startswith("!"):
                continue
            separator = "=" if "=" in line else ":"
            require(separator in line, f"{path}: malformed property {raw!r}")
            key, value = line.split(separator, 1)
            properties[key.strip()] = value.strip()
    except OSError as error:
        raise ValidationError(f"{path}: could not read profile metadata: {error}") from error

    expected = 1.0 if profile == "test-100" else 0.50
    require(properties.get("profile") == profile,
            f"{path}: expected profile={profile}, found {properties.get('profile')!r}")
    try:
        chance = float(properties.get("tailwind_trader_offer_chance", "nan"))
    except ValueError as error:
        raise ValidationError(f"{path}: invalid Tailwind trader offer chance") from error
    require(abs(chance - expected) < 1.0e-6,
            f"{path}: expected Tailwind trader chance {expected}, found {chance}")

    for name, release_chance in {"glowcap": 0.50, "echolocator": 0.55, "bastion": 0.90}.items():
        try:
            actual = float(properties.get(f"{name}_loot_chance", "nan"))
        except ValueError as error:
            raise ValidationError(f"{path}: invalid {name}_loot_chance") from error
        expected_chance = 1.0 if profile == "test-100" else release_chance
        require(abs(actual - expected_chance) < 1.0e-6,
                f"{path}: expected {name}_loot_chance={expected_chance}, found {actual}")

    expected_magnetism = 1.0 if profile == "test-100" else 0.30
    for key in ("magnetism_crimson_pole_drop_chance", "magnetism_azure_pole_drop_chance"):
        try:
            magnetism_chance = float(properties.get(key, "nan"))
        except ValueError as error:
            raise ValidationError(f"{path}: invalid {key}") from error
        require(abs(magnetism_chance - expected_magnetism) < 1.0e-6,
                f"{path}: expected {key}={expected_magnetism}, found {magnetism_chance}")



def validate_wellspring_resources(root: Path) -> None:
    recipe_path = root / "data" / "arcanevault" / "recipe" / "wellspring_vessel.json"
    recipe = require_object(load_json(recipe_path), str(recipe_path))
    require(recipe.get("type") == "minecraft:crafting_shaped",
            f"{recipe_path}: Wellspring Vessel must use a shaped crafting recipe")
    require(recipe.get("pattern") == ["IDI", "IAI", "IWI"],
            f"{recipe_path}: Wellspring Vessel recipe pattern changed")
    expected_key = {
        "I": "minecraft:iron_ingot",
        "D": "minecraft:diamond",
        "A": "minecraft:experience_bottle",
        "W": "minecraft:water_bucket",
    }
    require(recipe.get("key") == expected_key,
            f"{recipe_path}: Wellspring Vessel ingredients changed")
    require(recipe.get("result") == {"id": "arcanevault:wellspring_vessel", "count": 1},
            f"{recipe_path}: expected one non-stackable Wellspring Vessel result")

    egapple_path = root / "data" / "arcanevault" / "recipe" / "egapple.json"
    egapple = require_object(load_json(egapple_path), str(egapple_path))
    require(egapple.get("type") == "minecraft:crafting_shaped",
            f"{egapple_path}: E'Gapple must use a shaped crafting recipe")
    require(egapple.get("pattern") == ["GGG", "GAG", "GGG"],
            f"{egapple_path}: eight gold ingots must surround a golden apple")
    require(egapple.get("key") == {"G": "minecraft:gold_ingot", "A": "minecraft:golden_apple"},
            f"{egapple_path}: E'Gapple ingredients changed")
    result = require_object(egapple.get("result"), f"{egapple_path}.result")
    require(result.get("id") == "minecraft:enchanted_golden_apple" and result.get("count") == 1,
            f"{egapple_path}: expected one enchanted golden apple")
    require(result.get("components", {}).get("minecraft:custom_name") == '{"text":"E\'Gapple"}',
            f"{egapple_path}: result must be named E'Gapple")

    model_path = root / "assets" / "arcanevault" / "items" / "wellspring_vessel.json"
    model = require_object(load_json(model_path), str(model_path))
    require(model.get("model") == {
                "type": "minecraft:model",
                "model": "minecraft:item/experience_bottle",
            }, f"{model_path}: Wellspring Vessel must reuse the vanilla Experience Bottle model")

    parents = {
        1: "arcanevault:talent_tree/passive/resource",
        2: "arcanevault:talent_tree/passive/resource/wellspring_1",
        3: "arcanevault:talent_tree/passive/resource/wellspring_2",
    }
    targets = {1: "1.500 XP", 2: "3.000 XP", 3: "5.500 XP"}
    multipliers = {
        1: "2x Player · 3x Leyline",
        2: "3x Player · 5x Leyline",
        3: "4x Player · 7x Leyline",
    }
    for level in range(1, 4):
        path = (root / "resourcepacks" / "talent_tree" / "data" / "arcanevault"
                / "advancement" / "talent_tree" / "passive" / "resource"
                / f"wellspring_{level}.json")
        data = require_object(load_json(path), str(path))
        require(data.get("parent") == parents[level],
                f"{path}: incorrect Wellspring advancement parent")
        display = require_object(data.get("display"), f"{path}.display")
        icon = require_object(display.get("icon"), f"{path}.display.icon")
        require(icon.get("id") == "minecraft:experience_bottle",
                f"{path}: Wellspring advancement must use the Vessel icon")
        require(data.get("criteria") == {"unlock": {"trigger": "minecraft:impossible"}},
                f"{path}: Wellspring unlock must be awarded only by server logic")
        require(data.get("requirements") == [["unlock"]],
                f"{path}: invalid Wellspring unlock requirements")
        title = require_component_array(display.get("title"), f"{path}.display.title")
        require(title == f"Wellspring {['', 'I', 'II', 'III'][level]}",
                f"{path}: unexpected Wellspring title")
        title_component = display["title"][0]
        require(title_component.get("color") == "#55FFFF" and title_component.get("bold") is True,
                f"{path}: Wellspring title must use bold cyan styling")
        description = require_component_array(display.get("description"), f"{path}.display.description")
        require(multipliers[level] in description and targets[level] in description
                and "Wellspring Vessel" in description and "Prasyarat:" in description,
                f"{path}: missing multiplier, Vessel, prerequisite, or XP cost details")

    alveus_path = (root / "resourcepacks" / "talent_tree" / "data" / "arcanevault"
                   / "advancement" / "talent_tree" / "skill" / "utility" / "alveus.json")
    alveus = require_object(load_json(alveus_path), str(alveus_path))
    require(alveus.get("parent") == "arcanevault:talent_tree/skill/utility",
            f"{alveus_path}: Alveus must remain under Skill / Utility")
    require(alveus.get("criteria") == {"unlock": {"trigger": "minecraft:impossible"}}
            and alveus.get("requirements") == [["unlock"]],
            f"{alveus_path}: Alveus must be awarded only by server-side unlock logic")
    alveus_display = require_object(alveus.get("display"), f"{alveus_path}.display")
    alveus_title = require_component_array(alveus_display.get("title"), f"{alveus_path}.display.title")
    require(alveus_title == "Alveus" and alveus_display["title"][0].get("color") == "#FFD166"
            and alveus_display["title"][0].get("bold") is True,
            f"{alveus_path}: Alveus title styling changed")
    alveus_description = require_component_array(
        alveus_display.get("description"), f"{alveus_path}.display.description")
    require("Single-level Talent" in alveus_description and "3.000 XP" in alveus_description
            and "Leyline Bank XP" in alveus_description,
            f"{alveus_path}: Alveus description is missing its type, unlock cost, or effect")

    language_path = root / "assets" / "arcanevault" / "lang" / "en_us.json"
    language = require_object(load_json(language_path), str(language_path))
    require(language.get("item.arcanevault.wellspring_vessel") == "Wellspring Vessel",
            f"{language_path}: missing Wellspring Vessel item name")



def validate_custom_item_resources(root: Path) -> None:
    expected_models = {
        "damaged_heirloom": "minecraft:item/echo_shard",
        "wellspring_vessel": "minecraft:item/experience_bottle",
        "oathkeepers_heirloom": "minecraft:item/echo_shard",
        "oathkeepers_sigil": "minecraft:item/nether_star",
    }
    for item_id, vanilla_model in expected_models.items():
        path = root / "assets" / "arcanevault" / "items" / f"{item_id}.json"
        data = require_object(load_json(path), str(path))
        require(data.get("model") == {"type": "minecraft:model", "model": vanilla_model},
                f"{path}: custom item must use the approved vanilla base model")
    recipe_path = root / "data" / "arcanevault" / "recipe" / "oathkeepers_heirloom.json"
    recipe = require_object(load_json(recipe_path), str(recipe_path))
    require(recipe.get("result") == {"id": "arcanevault:oathkeepers_heirloom", "count": 1},
            f"{recipe_path}: First Forging catalyst must use the registered ArcaneVault item")

    for item_id in ("crimson_crystal", "azure_crystal", "crimson_pole", "azure_pole", "magnet"):
        item_path = root / "assets" / "arcanevault" / "items" / f"{item_id}.json"
        item_data = require_object(load_json(item_path), str(item_path))
        require(item_data.get("model") == {"type": "minecraft:model", "model": f"arcanevault:item/{item_id}"},
                f"{item_path}: Magnetism item must use its dedicated model")
        model_path = root / "assets" / "arcanevault" / "models" / "item" / f"{item_id}.json"
        model_data = require_object(load_json(model_path), str(model_path))
        require(model_data.get("parent") == "minecraft:item/generated"
                and model_data.get("textures", {}).get("layer0") == f"arcanevault:item/{item_id}",
                f"{model_path}: invalid generated item model or texture")
        texture_path = root / "assets" / "arcanevault" / "textures" / "item" / f"{item_id}.png"
        require(texture_path.is_file() and texture_path.stat().st_size > 32,
                f"{texture_path}: Magnetism item texture is missing or empty")

    for color in ("crimson", "azure"):
        pole_recipe_path = root / "data" / "arcanevault" / "recipe" / f"{color}_pole.json"
        pole_recipe = require_object(load_json(pole_recipe_path), str(pole_recipe_path))
        require(pole_recipe.get("type") == "minecraft:crafting_shaped"
                and pole_recipe.get("pattern") == ["I", "C", "I"]
                and pole_recipe.get("key") == {"I": "minecraft:iron_ingot", "C": f"arcanevault:{color}_crystal"}
                and pole_recipe.get("result") == {"id": f"arcanevault:{color}_pole", "count": 1},
                f"{pole_recipe_path}: {color.title()} Pole must be crafted vertically from its Crystal and two Iron Ingots")

    magnet_recipe_path = root / "data" / "arcanevault" / "recipe" / "magnet.json"
    magnet_recipe = require_object(load_json(magnet_recipe_path), str(magnet_recipe_path))
    require(magnet_recipe.get("type") == "minecraft:crafting_shaped"
            and magnet_recipe.get("pattern") == ["PA"]
            and magnet_recipe.get("key") == {"P": "arcanevault:crimson_pole", "A": "arcanevault:azure_pole"}
            and magnet_recipe.get("result") == {"id": "arcanevault:magnet", "count": 1},
            f"{magnet_recipe_path}: Magnet must be crafted from one Crimson Pole and one Azure Pole")



def validate_talent_tree(root: Path) -> None:
    """Validate colored Text Component arrays and the complete Talent Tree layout."""
    base = (root / "resourcepacks" / "talent_tree" / "data" / "arcanevault"
            / "advancement" / "talent_tree")

    for path in base.rglob("*.json"):
        data = require_object(load_json(path), str(path))
        display = require_object(data.get("display"), f"{path}.display")
        require_component_array(display.get("title"), f"{path}.display.title")
        require_component_array(display.get("description"), f"{path}.display.description")

    root_path = base / "root.json"
    root_data = require_object(load_json(root_path), str(root_path))
    root_display = require_object(root_data.get("display"), f"{root_path}.display")
    require(require_component_array(root_display.get("title"), f"{root_path}.display.title")
            == "ArcaneVault Talent Tree",
            f"{root_path}: unexpected Talent Tree title")
    root_title = root_display["title"][0]
    require(root_title.get("color") == "#E0A3FF" and root_title.get("bold") is True,
            f"{root_path}: root title must be bold lavender")
    root_description = require_component_array(
        root_display.get("description"), f"{root_path}.display.description")
    require(all(branch in root_description for branch in ("Passive", "Skill", "Ability"))
            and "klik kanan" in root_description.lower(),
            f"{root_path}: missing main branches or node-unlock instructions")

    main_talents = {
        "passive": ("Passive", "#55AAFF"),
        "skill": ("Skill", "#FFAA00"),
        "ability": ("Ability", "#FF5555"),
    }
    category_icons = {
        "defensive": "minecraft:turtle_helmet",
        "exploration": "minecraft:spyglass",
        "mobility": "minecraft:wind_charge",
        "offensive": "minecraft:trident",
        "resource": "minecraft:wheat",
        "support": "minecraft:honey_bottle",
        "utility": "minecraft:repeater",
        "global_passive": "minecraft:sunflower",
    }
    category_descriptions = {
        "offensive": "daya serang",
        "defensive": "ketahanan tubuh",
        "mobility": "kecepatan gerak",
        "support": "Efek bantuan",
        "utility": "Kemudahan mekanik",
        "exploration": "Navigasi dunia",
        "resource": "Perolehan, penggandaan",
        "global_passive": "Efek pasif yang berlaku secara global",
    }

    for branch, (title, color) in main_talents.items():
        path = base / f"{branch}.json"
        data = require_object(load_json(path), str(path))
        require(data.get("parent") == "arcanevault:talent_tree/root",
                f"{path}: main Talent must connect to the Talent Tree root")
        display = require_object(data.get("display"), f"{path}.display")
        require(require_component_array(display.get("title"), f"{path}.display.title") == title,
                f"{path}: expected main Talent title {title}")
        title_component = display["title"][0]
        require(title_component.get("color") == color and title_component.get("bold") is True,
                f"{path}: incorrect main Talent title color or style")
        main_description = require_component_array(
            display.get("description"), f"{path}.display.description")
        require("Penanda jalur" in main_description and "Efek:" in main_description,
                f"{path}: main Talent must explain its effect and marker role")

        branch_category_icons = dict(category_icons)
        if branch != "passive":
            branch_category_icons.pop("global_passive")
        for category, icon_id in branch_category_icons.items():
            category_path = base / branch / f"{category}.json"
            category_data = require_object(load_json(category_path), str(category_path))
            require(category_data.get("parent") == f"arcanevault:talent_tree/{branch}",
                    f"{category_path}: incorrect Sub Talent parent")
            category_display = require_object(category_data.get("display"),
                                              f"{category_path}.display")
            category_title = require_component_array(
                category_display.get("title"), f"{category_path}.display.title")
            expected_category_title = "Global Passive" if category == "global_passive" else category.title()
            require(category_title == expected_category_title,
                    f"{category_path}: incorrect Sub Talent title")
            require(category_display["title"][0].get("color") == "#9AD1FF"
                    and category_display["title"][0].get("bold") is True,
                    f"{category_path}: Sub Talent title must use bold light-blue styling")
            icon = require_object(category_display.get("icon"),
                                  f"{category_path}.display.icon")
            require(icon.get("id") == icon_id,
                    f"{category_path}: Sub Talent icon must match the shared category icon")
            description = require_component_array(
                category_display.get("description"), f"{category_path}.display.description")
            require("Penanda kategori; tidak memiliki syarat pembuka." in description
                    and category_descriptions[category].lower() in description.lower(),
                    f"{category_path}: missing category specialization or marker note")

    global_passive_path = base / "passive" / "global_passive.json"
    global_passive = require_object(load_json(global_passive_path), str(global_passive_path))
    require(global_passive.get("parent") == "arcanevault:talent_tree/passive",
            f"{global_passive_path}: Global Passive must be a Passive SubTalent")
    photosynthesis_path = base / "passive" / "global_passive" / "photosynthesis.json"
    photosynthesis = require_object(load_json(photosynthesis_path), str(photosynthesis_path))
    require(photosynthesis.get("parent") == "arcanevault:talent_tree/passive/global_passive",
            f"{photosynthesis_path}: Photosynthesis must be a child of Global Passive")
    require(not (base / "passive" / "survival.json").exists(),
            f"{base}: replaced Nature & Survival SubTalent category must be removed")
    legacy_photosynthesis_path = base / "passive" / "survival" / "photosynthesis.json"
    legacy_photosynthesis = require_object(load_json(legacy_photosynthesis_path),
                                           str(legacy_photosynthesis_path))
    legacy_display = require_object(legacy_photosynthesis.get("display"),
                                    f"{legacy_photosynthesis_path}.display")
    require(legacy_photosynthesis.get("parent") == "arcanevault:talent_tree/passive/global_passive"
            and legacy_display.get("hidden") is True,
            f"{legacy_photosynthesis_path}: legacy unlock alias must remain hidden under Global Passive")

    alveus_path = base / "skill" / "utility" / "alveus.json"
    require(alveus_path.is_file(), f"{base}: Alveus Talent node is missing")

    magnetism_path = base / "skill" / "utility" / "magnetism.json"
    require(magnetism_path.is_file(), f"{base}: Magnetism Talent node is missing")
    magnetism = require_object(load_json(magnetism_path), str(magnetism_path))
    require(magnetism.get("parent") == "arcanevault:talent_tree/skill/utility",
            f"{magnetism_path}: Magnetism must be a Skill/Utility child")
    magnetism_display = require_object(magnetism.get("display"), f"{magnetism_path}.display")
    require(require_component_array(magnetism_display.get("title"), f"{magnetism_path}.display.title") == "Magnetism",
            f"{magnetism_path}: incorrect node title")
    require(require_object(magnetism_display.get("icon"), f"{magnetism_path}.display.icon").get("id") == "arcanevault:magnet",
            f"{magnetism_path}: node icon must be the Magnet item")
    magnetism_description = require_component_array(magnetism_display.get("description"),
                                                     f"{magnetism_path}.display.description").lower()
    require("magnet" in magnetism_description and "1,5" in magnetism_description and "xp orb" in magnetism_description,
            f"{magnetism_path}: missing Magnet requirement or approved range bonuses")

    require(not (base / "talent.json").exists() and not (base / "talent").exists(),
            f"{base}: obsolete Talent branch must be renamed to Skill")



def validate_sanctuary_worldgen(root: Path) -> None:
    """Validate vanilla Sanctuary worldgen resources and the spawn exclusion layout."""
    data = root / "data" / "arcanevault"
    pool_path = data / "worldgen" / "template_pool" / "sanctuary.json"
    pool = require_object(load_json(pool_path), str(pool_path))
    elements = pool.get("elements")
    require(isinstance(elements, list) and len(elements) == 1,
            f"{pool_path}: Sanctuary must use exactly one template element")
    element = require_object(elements[0].get("element"), f"{pool_path}.elements[0].element")
    require(element.get("element_type") == "minecraft:single_pool_element"
            and element.get("location") == "arcanevault:sanctuary"
            and element.get("projection") == "rigid",
            f"{pool_path}: expected a rigid single_pool_element referencing arcanevault:sanctuary")
    require(pool.get("fallback") == "minecraft:empty",
            f"{pool_path}: fallback must be minecraft:empty")

    structure_path = data / "worldgen" / "structure" / "sanctuary.json"
    structure = require_object(load_json(structure_path), str(structure_path))
    require(structure.get("type") == "minecraft:jigsaw"
            and structure.get("start_pool") == "arcanevault:sanctuary"
            and structure.get("biomes") == "#arcanevault:has_structure/sanctuary"
            and structure.get("terrain_adaptation") == "beard_thin"
            and structure.get("start_height") == {"absolute": -1}
            and structure.get("project_start_to_heightmap") == "WORLD_SURFACE_WG"
            and structure.get("size") == 0,
            f"{structure_path}: invalid vanilla jigsaw, surface-minus-one, or terrain-adaptation settings")

    biome_tag_path = data / "tags" / "worldgen" / "biome" / "has_structure" / "sanctuary.json"
    biome_tag = require_object(load_json(biome_tag_path), str(biome_tag_path))
    biome_values = biome_tag.get("values")
    require(biome_tag.get("replace") is False and isinstance(biome_values, list)
            and "minecraft:plains" in biome_values and len(biome_values) >= 20,
            f"{biome_tag_path}: expected a non-empty Overworld land-biome tag")
    require(not any("ocean" in value or value in ("minecraft:river", "minecraft:frozen_river")
                    for value in biome_values),
            f"{biome_tag_path}: ocean or river biomes must not be valid Sanctuary biomes")

    sanctuary_set_path = data / "worldgen" / "structure_set" / "sanctuary.json"
    sanctuary_set = require_object(load_json(sanctuary_set_path), str(sanctuary_set_path))
    placement = require_object(sanctuary_set.get("placement"), f"{sanctuary_set_path}.placement")
    exclusion = require_object(placement.get("exclusion_zone"), f"{sanctuary_set_path}.placement.exclusion_zone")
    require(placement.get("type") == "minecraft:random_spread"
            and placement.get("spacing") == 96
            and placement.get("separation") == 24
            and placement.get("spread_type") == "triangular"
            and exclusion == {"other_set": "arcanevault:spawn_exclusion", "chunk_count": 16},
            f"{sanctuary_set_path}: Sanctuary must use random_spread and the vanilla spawn exclusion zone")

    spawn_set_path = data / "worldgen" / "structure_set" / "spawn_exclusion.json"
    spawn_set = require_object(load_json(spawn_set_path), str(spawn_set_path))
    spawn_placement = require_object(spawn_set.get("placement"), f"{spawn_set_path}.placement")
    require(spawn_placement.get("type") == "minecraft:dimension_origin",
            f"{spawn_set_path}: spawn exclusion marker set must use a vanilla dimension_origin placement")

    anchor_path = data / "worldgen" / "structure" / "spawn_exclusion_anchor.json"
    anchor = require_object(load_json(anchor_path), str(anchor_path))
    require(anchor.get("type") == "minecraft:jigsaw"
            and anchor.get("biomes") == "#arcanevault:spawn_exclusion_anchor"
            and anchor.get("start_pool") == "minecraft:empty",
            f"{anchor_path}: spawn exclusion anchors must use the vanilla empty pool and an eligible biome tag")
    anchor_biome_tag_path = data / "tags" / "worldgen" / "biome" / "spawn_exclusion_anchor.json"
    anchor_biome_tag = require_object(load_json(anchor_biome_tag_path), str(anchor_biome_tag_path))
    require(anchor_biome_tag.get("replace") is False
            and anchor_biome_tag.get("values") == ["#minecraft:is_overworld"],
            f"{anchor_biome_tag_path}: anchor biome tag must be non-empty and cover the Overworld")
    never_generate_path = data / "tags" / "worldgen" / "biome" / "never_generate.json"
    require(not never_generate_path.exists(),
            f"{never_generate_path}: obsolete empty biome tag must be removed; it prevents vanilla ring positions from being generated")

    template_path = data / "structure" / "sanctuary.nbt"
    require(template_path.is_file() and template_path.stat().st_size > 0,
            f"{template_path}: existing Sanctuary NBT template must be preserved")

    service_path = root.parent / "java" / "com" / "usuup" / "arcanevault" / "SanctuaryService.java"
    if service_path.is_file():
        service_text = service_path.read_text(encoding="utf-8")
        require("placeInWorld" not in service_text and "addFreshEntity" not in service_text
                and "item_display" not in service_text,
                f"{service_path}: legacy manual template placement or manual sword-entity creation remains")
        require("getStructureWithPieceAt" in service_text and "Blocks.CRYING_OBSIDIAN" in service_text
                and ".isAir()" in service_text and "Blocks.STONE" in service_text
                and "selectDynamicAnchor" in service_text
                and "isSanctuaryPlacementAllowed" in service_text
                and "SPAWN_EXCLUSION_SET_ID" in service_text
                and ("ServerLevelEvents.LOAD" in service_text or "ServerWorldEvents.LOAD" in service_text)
                and "ServerTickEvents.START_SERVER_TICK" in service_text
                and "SuggestCommand" in service_text,
                f"{service_path}: dynamic marker detection or air-only stone support logic is missing")

    # Source validation runs against src/main/resources, while the release
    # validation runs against an extracted JAR. The latter contains .class files
    # at the resource root, not the original Java source tree.
    exclusion_mixin_source = root.parent / "java" / "com" / "usuup" / "arcanevault" / "mixin" / "SanctuarySpawnExclusionZoneMixin.java"
    exclusion_mixin_class = root / "com" / "usuup" / "arcanevault" / "mixin" / "SanctuarySpawnExclusionZoneMixin.class"
    mixin_config_path = root / "arcanevault.mixins.json"
    require((exclusion_mixin_source.is_file() or exclusion_mixin_class.is_file())
            and "SanctuarySpawnExclusionZoneMixin" in mixin_config_path.read_text(encoding="utf-8"),
            f"{root}: live Sanctuary spawn-exclusion mixin class is missing or not registered in the common mixin config")

    initializer_path = root.parent / "java" / "com" / "usuup" / "arcanevault" / "ArcaneVault.java"
    if initializer_path.is_file():
        initializer_text = initializer_path.read_text(encoding="utf-8")
        require("SanctuaryService.onPlayerJoin" not in initializer_text,
                f"{initializer_path}: retired automatic Sanctuary generation hook remains")

    game_test_path = root.parent.parent / "gametest" / "java" / "com" / "usuup" / "arcanevault" / "SanctuaryGameTests.java"
    if game_test_path.is_file():
        game_test_text = game_test_path.read_text(encoding="utf-8")
        require(game_test_text.count("@GameTest") >= 5
                and "applyInteractionsWithOtherStructures" in game_test_text
                and "isSanctuaryPlacementAllowedForGameTest" in game_test_text
                and ("isIgnoreEntities" in game_test_text or "ignoreEntities" in game_test_text)
                and "fillSupportColumnBelowLowestBlockForGameTest" in game_test_text,
                f"{game_test_path}: Sanctuary worldgen, entity, spawn, and support GameTests are incomplete")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", type=Path, default=Path("src/main/resources"),
                        help="resource root; source resources or an extracted JAR")
    parser.add_argument("--loot-profile", choices=("release", "approved", "test-100"), default="test-100",
                        help="validate release/approved loot odds or the testing-only guaranteed profile")
    args = parser.parse_args()
    root = args.root.resolve()
    require(root.is_dir(), f"resource root does not exist: {root}")

    json_files = sorted(root.rglob("*.json"))
    require(bool(json_files), f"no JSON resources found under {root}")
    require(
        not any("gambler" in path.name.lower() for path in json_files),
        f"{root}: retired Gambler JSON resources must be removed",
    )
    for path in json_files:
        content = path.read_text(encoding="utf-8")
        require(
            "arcanevault:gambler" not in content
            and "enchantment.arcanevault.gambler" not in content,
            f"{path}: retired Gambler registry or translation reference remains",
        )
    for path in json_files:
        load_json(path)

    profile = "release" if args.loot_profile == "approved" else args.loot_profile
    for name, targets in ELYTRA_ENCHANTMENTS.items():
        validate_native_enchantment(root, name)
        validate_penchant_definition(root, name)
        validate_loot_modification(root, name, targets, profile)

    for name, (targets, _empty_weight, _book_weight) in NEW_ENCHANTMENT_LOOT.items():
        validate_loot_modification(root, name, targets, profile)

    validate_build_profile(root, profile)
    validate_quarry_enchantment(root)
    validate_penchant_definition(root, QUARRY_ENCHANTMENT)
    validate_preservation_enchantment(root)
    validate_leyline_enchantment(root)
    validate_oathstrike_enchantment(root)
    validate_oathvolley_enchantment(root)
    validate_2_9_enchantments(root)
    validate_tags(root)
    validate_language(root)
    validate_custom_item_resources(root)
    validate_oathstrike_sounds(root)
    validate_wellspring_resources(root)
    validate_talent_tree(root)
    validate_sanctuary_worldgen(root)

    print(f"Validated JSON syntax for {len(json_files)} resource files.")
    print(f"Validated Minecraft enchantment structure including Oathstrike, Oathvolley, Glowcap, Echolocator and Bastion, Magnetism item/Talent resources, Penchant definitions/exclusions, Parry sound resources, loot profile={profile}, embedded build profile, tags, and en_us/id_id translations and registered custom item models.")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except ValidationError as error:
        print(f"RESOURCE VALIDATION FAILED: {error}", file=sys.stderr)
        raise SystemExit(1)
