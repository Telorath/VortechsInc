"""Check or export the machining part models and multipart Red Copper Cable models."""

import argparse
import difflib
import json
from pathlib import Path


ASSETS = Path("assets/vortechsinc")
RESOURCES = Path(__file__).resolve().parents[1] / "src/main/resources"


def machining_part_models():
    for material in ("iron", "copper", "gold", "red_copper", "blue_iron"):
        for shape in ("plate", "rod", "gear", "coil"):
            part = f"{material}_{shape}"
            item_model = f"vortechsinc:item/{part}"
            yield ASSETS / f"items/{part}.json", {
                "model": {"type": "minecraft:model", "model": item_model},
            }
            yield ASSETS / f"models/item/{part}.json", {
                "parent": "minecraft:item/generated",
                "textures": {"layer0": item_model},
            }


CABLE_ARMS = {
    "down": ([6, 0, 6], [10, 6, 10]),
    "up": ([6, 10, 6], [10, 16, 10]),
    "north": ([6, 6, 0], [10, 10, 6]),
    "south": ([6, 6, 10], [10, 10, 16]),
    "west": ([0, 6, 6], [6, 10, 10]),
    "east": ([10, 6, 6], [16, 10, 10]),
}


def cable_model(start, end):
    texture = "vortechsinc:block/red_copper_cable"
    return {
        "parent": "minecraft:block/block",
        "textures": {"cable": texture, "particle": texture},
        "elements": [{
            "from": start,
            "to": end,
            "faces": {
                direction: {"texture": "#cable", "uv": [0, 0, 16, 16]}
                for direction in CABLE_ARMS
            },
        }],
    }


def cable_models():
    block_models = ASSETS / "models/block"
    yield block_models / "red_copper_cable_core.json", cable_model([6, 6, 6], [10, 10, 10])
    parts = [{"apply": {"model": "vortechsinc:block/red_copper_cable_core"}}]
    for direction, (start, end) in CABLE_ARMS.items():
        name = f"red_copper_cable_{direction}"
        yield block_models / f"{name}.json", cable_model(start, end)
        parts.append({
            "when": {direction: "true"},
            "apply": {"model": f"vortechsinc:block/{name}"},
        })
    yield ASSETS / "blockstates/red_copper_cable.json", {"multipart": parts}
    yield ASSETS / "models/item/red_copper_cable.json", cable_model([0, 6, 6], [16, 10, 10])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, help="Export to this directory instead of checking the repository")
    args = parser.parse_args()

    models = dict(machining_part_models())
    models.update(cable_models())
    differs = False
    for path, model in models.items():
        generated = json.dumps(model, indent=2) + "\n"
        if args.output is not None:
            destination = args.output / path
            destination.parent.mkdir(parents=True, exist_ok=True)
            destination.write_text(generated, encoding="utf-8", newline="\n")
            continue

        committed = RESOURCES / path
        if not committed.is_file():
            print(f"Missing {path.as_posix()}")
            differs = True
            continue
        current = committed.read_text(encoding="utf-8")
        if current != generated:
            differs = True
            diff = difflib.unified_diff(
                current.splitlines(keepends=True),
                generated.splitlines(keepends=True),
                fromfile=f"committed/{path.as_posix()}",
                tofile=f"generated/{path.as_posix()}",
            )
            print("".join(diff), end="")

    if args.output is not None:
        print(f"Exported {len(models)} JSON files to {args.output}")
    elif not differs:
        print(f"All {len(models)} generated JSON files match the repository")
    return int(differs)


if __name__ == "__main__":
    raise SystemExit(main())
