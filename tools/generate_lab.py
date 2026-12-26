"""Generate the isolated single-player Test Lab data pack."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / "test-lab" / "pack"
FUNCTIONS = PACK / "data" / "bladecraft_lab" / "function"
REGIONS = [
    ("Combat Arena", "combat", "red"),
    ("Animation Lab", "animation", "orange"),
    ("Anatomy Lab", "anatomy", "yellow"),
    ("Cutting Lab", "cutting", "lime"),
    ("Armor & Material Lab", "armor", "cyan"),
    ("Performance Lab", "performance", "blue"),
    ("Boss Lab", "boss", "purple"),
]
MOBS = ("zombie", "skeleton", "spider", "cow", "pig", "iron_golem", "enderman")
BOSSES = ("ravager", "warden", "wither")
ARMOR = ("leather", "chainmail", "iron", "golden", "diamond", "netherite")
COUNTS = (1, 10, 25, 50, 100)
LOAD = "execute in minecraft:overworld run forceload add 0 0 240 48"
UNLOAD = "execute in minecraft:overworld run forceload remove 0 0 240 48"


def summon(entity, x, y, z, region, extra=""):
    tags = f'["bc_lab","bc_lab_{region}"]'
    if entity != "armor_stand":
        extra += ',DeathLootTable:"minecraft:empty",HandDropChances:[0f,0f],ArmorDropChances:[0f,0f,0f,0f]'
    if entity in ("zombie", "skeleton"):
        # An unbreakable helmet keeps daylight from changing test populations.
        extra += ',ArmorItems:[{},{},{},{id:"minecraft:leather_helmet",count:1,components:{"minecraft:unbreakable":{}}}]'
    return f"summon minecraft:{entity} {x} {y} {z} {{Tags:{tags}{extra}}}"


def sign(x, name, number):
    words = name.split()
    lines = [" ".join(words[:2]), " ".join(words[2:]), f"Region {number}", ""]
    messages = ",".join("'" + json.dumps({"text": s}) + "'" for s in lines)
    return (f"setblock {x+12} 101 2 minecraft:oak_sign[rotation=0]"
            + "{front_text:{messages:[" + messages + "]}}")


def region_layout(index):
    name, region, color = REGIONS[index]
    x = index * 32
    width, depth = (48, 48) if region == "boss" else (25, 25)
    right, back = x + width - 1, depth - 1
    lines = [
        f"kill @e[tag=bc_lab_{region}]",
        f"fill {x} 101 0 {right} 109 {back} minecraft:air",
        f"fill {x} 100 0 {right} 100 {back} minecraft:{color}_concrete",
        f"fill {x} 100 0 {right} 100 0 minecraft:white_concrete",
        f"fill {x} 100 {back} {right} 100 {back} minecraft:white_concrete",
        f"fill {x} 100 0 {x} 100 {back} minecraft:white_concrete",
        f"fill {right} 100 0 {right} 100 {back} minecraft:white_concrete",
        f"fill {x} 101 0 {right} 101 0 minecraft:oak_fence",
        f"fill {x} 101 {back} {right} 101 {back} minecraft:oak_fence",
        f"fill {x} 101 0 {x} 101 {back} minecraft:oak_fence",
        f"fill {right} 101 0 {right} 101 {back} minecraft:oak_fence",
        f"fill {x+11} 101 {back} {x+13} 101 {back} minecraft:air",
    ]
    for a, b in ((x+1, 1), (right-1, 1), (x+1, back-1), (right-1, back-1)):
        lines.append(f"setblock {a} 100 {b} minecraft:sea_lantern")
    lines.append(sign(x, name, index + 1))
    if region == "combat":
        for dx in (6, 12, 18):
            lines.append(f"fill {x+dx-1} 100 7 {x+dx+1} 100 9 minecraft:gray_concrete")
    elif region == "animation":
        for dx in range(4, 23, 4):
            lines.append(f"fill {x+dx} 100 5 {x+dx} 100 21 minecraft:white_concrete")
            lines.append(f"fill {x+3} 100 {dx+2} {x+21} 100 {dx+2} minecraft:white_concrete")
    elif region == "anatomy":
        for n in range(6):
            px, pz = x + 5 + (n % 3) * 7, 8 + (n // 3) * 9
            lines.append(f"fill {px-1} 101 {pz-1} {px+1} 101 {pz+1} minecraft:stone_bricks")
    elif region == "cutting":
        for dx, height in ((5, 2), (11, 3), (17, 4)):
            lines.append(f"fill {x+dx} 101 9 {x+dx+2} {100+height} 11 minecraft:stone")
        lines.append(f"fill {x+5} 100 16 {x+19} 100 16 minecraft:quartz_block")
    elif region == "armor":
        for n, material in enumerate(ARMOR):
            items = ",".join('{id:"minecraft:' + material + '_' + piece + '",count:1}'
                             for piece in ("boots", "leggings", "chestplate", "helmet"))
            lines.append(summon("armor_stand", x+3+n*4, 101, 12, region,
                                ",NoGravity:1b,ShowArms:1b,ArmorItems:[" + items + "]"))
    elif region == "performance":
        for dx in (3, 21):
            lines.append(f"setblock {x+dx} 100 4 minecraft:sea_lantern")
    elif region == "boss":
        lines.append(f"fill {x+5} 100 5 {right-5} 100 5 minecraft:white_concrete")
    return lines


def scheduled(name, commands):
    """Load the lab chunks before executing commands in the overworld."""
    yield FUNCTIONS / (name + ".mcfunction"), (
        LOAD + "\nschedule function bladecraft_lab:internal/" + name + " 3s replace\n"
    )
    yield FUNCTIONS / ("internal/" + name + ".mcfunction"), (
        "\n".join(["execute in minecraft:overworld run " + c for c in commands]
                  + [UNLOAD]) + "\n"
    )


def files():
    yield PACK / "pack.mcmeta", json.dumps({
        "pack": {"pack_format": 48, "description": "BladeCraft isolated Test Lab"}
    }, indent=2) + "\n"
    layout = [region_layout(i) for i in range(len(REGIONS))]
    yield from scheduled("build", [c for region in layout for c in region] + [
        "tellraw @a {\"text\":\"BladeCraft Test Lab is ready\",\"color\":\"green\"}"
    ])
    for i, (_, region, _) in enumerate(REGIONS):
        yield from scheduled("reset/" + region, layout[i])
        x = i * 32
        yield FUNCTIONS / ("warp/" + region + ".mcfunction"), (
            f"execute in minecraft:overworld run tp @s {x+12} 105 21 180 25\n"
        )
    yield from scheduled("clear", ["kill @e[tag=bc_lab]"])
    drops = []
    for i, (_, region, _) in enumerate(REGIONS):
        size = 47 if region == "boss" else 24
        for kind in ("item", "experience_orb"):
            drops.append(f"kill @e[type=minecraft:{kind},x={i * 32},y=100,z=0,dx={size},dy=9,dz={size}]")
    yield from scheduled("clear_drops", drops)
    for n, mob in enumerate(MOBS):
        yield from scheduled("spawn/" + mob, [
            summon(mob, 6 + (n % 3) * 6, 101, 8 + (n // 3) * 4, "combat",
                   ",PersistenceRequired:1b")
        ])
    for boss in BOSSES:
        yield from scheduled("spawn/" + boss, [
            summon(boss, 216, 101, 24, "boss", ",NoAI:1b,PersistenceRequired:1b")
        ])
    specimens = []
    for n, mob in enumerate(MOBS[:6]):
        x, z = 64 + 5 + (n % 3) * 7, 8 + (n // 3) * 9
        specimens.append(summon(mob, x, 102, z, "anatomy", ",NoAI:1b,PersistenceRequired:1b"))
    yield from scheduled("scenario/anatomy", layout[2] + specimens)
    yield from scheduled("scenario/combat", layout[0] + [
        summon(mob, 6 + n * 6, 101, 8, "combat", ",PersistenceRequired:1b")
        for n, mob in enumerate(MOBS[:3])
    ])
    for count in COUNTS:
        mobs = []
        for n in range(count):
            x, z = 160 + 3 + (n % 10) * 2, 5 + (n // 10) * 2
            mobs.append(summon("zombie", x, 101, z, "performance", ",PersistenceRequired:1b"))
        yield from scheduled("scenario/performance_" + str(count), [*layout[5], *mobs])
    checks = []
    verify = []
    for i, (name, _, color) in enumerate(REGIONS):
        x = i * 32 + 12
        for pos, block in ((f"{i * 32 + 22} 100 22", f"minecraft:{color}_concrete"),
                           (f"{x} 101 2", "minecraft:oak_sign")):
            checks.append(f"if block {pos} {block}")
            verify.append(f"execute unless block {pos} {block} run tellraw @a "
                          + json.dumps({"text": f"Missing block in {name}", "color": "red"}))
    verify.append("execute " + " ".join(checks) + " run tellraw @a "
                  + json.dumps({"text": "All seven Lab regions verified", "color": "green"}))
    yield from scheduled("verify", verify)
    # Keep previously published function names usable.
    for old in ("construct", "verify_finish", "verify_loaded"):
        yield FUNCTIONS / (old + ".mcfunction"), "function bladecraft_lab:verify\n" if old != "construct" else "function bladecraft_lab:build\n"
    links = ["build", "verify", "clear", "clear_drops"]
    links += ["warp/" + r for _, r, _ in REGIONS]
    links += ["reset/" + r for _, r, _ in REGIONS]
    links += ["spawn/" + m for m in MOBS + BOSSES]
    links += ["scenario/anatomy", "scenario/combat"]
    links += ["scenario/performance_" + str(n) for n in COUNTS]
    help_lines = []
    for name in links:
        message = {"text": name, "color": "aqua", "clickEvent": {
            "action": "run_command", "value": "/function bladecraft_lab:" + name}}
        help_lines.append("tellraw @s " + json.dumps(message))
    yield FUNCTIONS / "help.mcfunction", "\n".join(help_lines) + "\n"


if __name__ == "__main__":
    for path, content in files():
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8", newline="\n")
