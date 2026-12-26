execute in minecraft:overworld run kill @e[tag=bc_lab_anatomy]
execute in minecraft:overworld run fill 64 101 0 88 109 24 minecraft:air
execute in minecraft:overworld run fill 64 100 0 88 100 24 minecraft:yellow_concrete
execute in minecraft:overworld run fill 64 100 0 88 100 0 minecraft:white_concrete
execute in minecraft:overworld run fill 64 100 24 88 100 24 minecraft:white_concrete
execute in minecraft:overworld run fill 64 100 0 64 100 24 minecraft:white_concrete
execute in minecraft:overworld run fill 88 100 0 88 100 24 minecraft:white_concrete
execute in minecraft:overworld run fill 64 101 0 88 101 0 minecraft:oak_fence
execute in minecraft:overworld run fill 64 101 24 88 101 24 minecraft:oak_fence
execute in minecraft:overworld run fill 64 101 0 64 101 24 minecraft:oak_fence
execute in minecraft:overworld run fill 88 101 0 88 101 24 minecraft:oak_fence
execute in minecraft:overworld run fill 75 101 24 77 101 24 minecraft:air
execute in minecraft:overworld run setblock 65 100 1 minecraft:sea_lantern
execute in minecraft:overworld run setblock 87 100 1 minecraft:sea_lantern
execute in minecraft:overworld run setblock 65 100 23 minecraft:sea_lantern
execute in minecraft:overworld run setblock 87 100 23 minecraft:sea_lantern
execute in minecraft:overworld run setblock 76 101 2 minecraft:oak_sign[rotation=0]{front_text:{messages:['{"text": "Anatomy Lab"}','{"text": ""}','{"text": "Region 3"}','{"text": ""}']}}
execute in minecraft:overworld run fill 68 101 7 70 101 9 minecraft:stone_bricks
execute in minecraft:overworld run fill 75 101 7 77 101 9 minecraft:stone_bricks
execute in minecraft:overworld run fill 82 101 7 84 101 9 minecraft:stone_bricks
execute in minecraft:overworld run fill 68 101 16 70 101 18 minecraft:stone_bricks
execute in minecraft:overworld run fill 75 101 16 77 101 18 minecraft:stone_bricks
execute in minecraft:overworld run fill 82 101 16 84 101 18 minecraft:stone_bricks
execute in minecraft:overworld run summon minecraft:zombie 69 102 8 {Tags:["bc_lab","bc_lab_anatomy"],NoAI:1b,PersistenceRequired:1b,DeathLootTable:"minecraft:empty",HandDropChances:[0f,0f],ArmorDropChances:[0f,0f,0f,0f],ArmorItems:[{},{},{},{id:"minecraft:leather_helmet",count:1,components:{"minecraft:unbreakable":{}}}]}
execute in minecraft:overworld run summon minecraft:skeleton 76 102 8 {Tags:["bc_lab","bc_lab_anatomy"],NoAI:1b,PersistenceRequired:1b,DeathLootTable:"minecraft:empty",HandDropChances:[0f,0f],ArmorDropChances:[0f,0f,0f,0f],ArmorItems:[{},{},{},{id:"minecraft:leather_helmet",count:1,components:{"minecraft:unbreakable":{}}}]}
execute in minecraft:overworld run summon minecraft:spider 83 102 8 {Tags:["bc_lab","bc_lab_anatomy"],NoAI:1b,PersistenceRequired:1b,DeathLootTable:"minecraft:empty",HandDropChances:[0f,0f],ArmorDropChances:[0f,0f,0f,0f]}
execute in minecraft:overworld run summon minecraft:cow 69 102 17 {Tags:["bc_lab","bc_lab_anatomy"],NoAI:1b,PersistenceRequired:1b,DeathLootTable:"minecraft:empty",HandDropChances:[0f,0f],ArmorDropChances:[0f,0f,0f,0f]}
execute in minecraft:overworld run summon minecraft:pig 76 102 17 {Tags:["bc_lab","bc_lab_anatomy"],NoAI:1b,PersistenceRequired:1b,DeathLootTable:"minecraft:empty",HandDropChances:[0f,0f],ArmorDropChances:[0f,0f,0f,0f]}
execute in minecraft:overworld run summon minecraft:iron_golem 83 102 17 {Tags:["bc_lab","bc_lab_anatomy"],NoAI:1b,PersistenceRequired:1b,DeathLootTable:"minecraft:empty",HandDropChances:[0f,0f],ArmorDropChances:[0f,0f,0f,0f]}
execute in minecraft:overworld run forceload remove 0 0 240 48
