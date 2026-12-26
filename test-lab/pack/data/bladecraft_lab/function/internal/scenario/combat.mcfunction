execute in minecraft:overworld run kill @e[tag=bc_lab_combat]
execute in minecraft:overworld run fill 0 101 0 24 109 24 minecraft:air
execute in minecraft:overworld run fill 0 100 0 24 100 24 minecraft:red_concrete
execute in minecraft:overworld run fill 0 100 0 24 100 0 minecraft:white_concrete
execute in minecraft:overworld run fill 0 100 24 24 100 24 minecraft:white_concrete
execute in minecraft:overworld run fill 0 100 0 0 100 24 minecraft:white_concrete
execute in minecraft:overworld run fill 24 100 0 24 100 24 minecraft:white_concrete
execute in minecraft:overworld run fill 0 101 0 24 101 0 minecraft:oak_fence
execute in minecraft:overworld run fill 0 101 24 24 101 24 minecraft:oak_fence
execute in minecraft:overworld run fill 0 101 0 0 101 24 minecraft:oak_fence
execute in minecraft:overworld run fill 24 101 0 24 101 24 minecraft:oak_fence
execute in minecraft:overworld run fill 11 101 24 13 101 24 minecraft:air
execute in minecraft:overworld run setblock 1 100 1 minecraft:sea_lantern
execute in minecraft:overworld run setblock 23 100 1 minecraft:sea_lantern
execute in minecraft:overworld run setblock 1 100 23 minecraft:sea_lantern
execute in minecraft:overworld run setblock 23 100 23 minecraft:sea_lantern
execute in minecraft:overworld run setblock 12 101 2 minecraft:oak_sign[rotation=0]{front_text:{messages:['{"text": "Combat Arena"}','{"text": ""}','{"text": "Region 1"}','{"text": ""}']}}
execute in minecraft:overworld run fill 5 100 7 7 100 9 minecraft:gray_concrete
execute in minecraft:overworld run fill 11 100 7 13 100 9 minecraft:gray_concrete
execute in minecraft:overworld run fill 17 100 7 19 100 9 minecraft:gray_concrete
execute in minecraft:overworld run summon minecraft:zombie 6 101 8 {Tags:["bc_lab","bc_lab_combat"],PersistenceRequired:1b,DeathLootTable:"minecraft:empty",HandDropChances:[0f,0f],ArmorDropChances:[0f,0f,0f,0f],ArmorItems:[{},{},{},{id:"minecraft:leather_helmet",count:1,components:{"minecraft:unbreakable":{}}}]}
execute in minecraft:overworld run summon minecraft:skeleton 12 101 8 {Tags:["bc_lab","bc_lab_combat"],PersistenceRequired:1b,DeathLootTable:"minecraft:empty",HandDropChances:[0f,0f],ArmorDropChances:[0f,0f,0f,0f],ArmorItems:[{},{},{},{id:"minecraft:leather_helmet",count:1,components:{"minecraft:unbreakable":{}}}]}
execute in minecraft:overworld run summon minecraft:spider 18 101 8 {Tags:["bc_lab","bc_lab_combat"],PersistenceRequired:1b,DeathLootTable:"minecraft:empty",HandDropChances:[0f,0f],ArmorDropChances:[0f,0f,0f,0f]}
execute in minecraft:overworld run forceload remove 0 0 240 48
