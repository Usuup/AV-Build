#!/usr/bin/env python3
"""Prepare ArcaneVault loot and runtime resources for a selected build profile."""
# The build workflow names the assembled JAR with the Axx milestone and selected profile.
from __future__ import annotations
import argparse, json
from pathlib import Path
from typing import Any
PROFILE_CHANCES={"test-100":1.0,"release":0.50}
MAGNETISM_DROP_CHANCES={"test-100":1.0,"release":0.30}
LOOT_RELEASE_WEIGHTS={"tailwind.json":(1,1),"thermal_glide.json":(11,9),"glowcap.json":(1,1),"echolocator.json":(9,11),"bastion.json":(1,9)}
NEW_ENCHANTMENT_CHANCES={"glowcap":0.50,"echolocator":0.55,"bastion":0.90}
def load_json(path:Path)->dict[str,Any]:
 with path.open("r",encoding="utf-8") as f:data=json.load(f)
 if not isinstance(data,dict):raise ValueError(f"{path}: expected JSON object")
 return data
def configure_loot(path:Path,profile:str)->None:
 data=load_json(path);pools=data.get("pools")
 if not isinstance(pools,list) or len(pools)!=1 or not isinstance(pools[0],dict):raise ValueError(f"{path}: expected exactly one loot-modification pool")
 pool=pools[0];entries=pool.get("entries")
 if not isinstance(entries,list):raise ValueError(f"{path}: expected entries array")
 books=[e for e in entries if isinstance(e,dict) and e.get("type")=="minecraft:item" and e.get("name")=="minecraft:book"]
 if len(books)!=1:raise ValueError(f"{path}: expected exactly one enchanted-book entry")
 book=dict(books[0])
 if profile=="test-100":book["weight"]=1;pool["entries"]=[book]
 else:
  if path.name not in LOOT_RELEASE_WEIGHTS:raise ValueError(f"{path}: no approved release weights")
  empty,weight=LOOT_RELEASE_WEIGHTS[path.name];book["weight"]=weight
  pool["entries"]=[{"type":"minecraft:empty","weight":empty},book]
 path.write_text(json.dumps(data,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
def main()->int:
 parser=argparse.ArgumentParser();parser.add_argument("--root",type=Path,default=Path("src/main/resources"));parser.add_argument("--profile",choices=("test-100","release"),required=True);args=parser.parse_args()
 root=args.root.resolve()
 if not root.is_dir():raise SystemExit(f"Resource root does not exist: {root}")
 loot=root/"data"/"arcanevault"/"penchant"/"loot_modification"
 for filename in LOOT_RELEASE_WEIGHTS:configure_loot(loot/filename,args.profile)
 magnet=MAGNETISM_DROP_CHANCES[args.profile]
 lines=[f"profile={args.profile}",f"tailwind_trader_offer_chance={PROFILE_CHANCES[args.profile]:.2f}",f"magnetism_crimson_pole_drop_chance={magnet:.2f}",f"magnetism_azure_pole_drop_chance={magnet:.2f}"]
 for name,release in NEW_ENCHANTMENT_CHANCES.items():lines.append(f"{name}_loot_chance={(1.0 if args.profile=='test-100' else release):.2f}")
 (root/"arcanevault-build.properties").write_text("\n".join(lines)+"\n",encoding="utf-8")
 print(f"Configured profile={args.profile} under {root}");return 0
if __name__=="__main__":raise SystemExit(main())
