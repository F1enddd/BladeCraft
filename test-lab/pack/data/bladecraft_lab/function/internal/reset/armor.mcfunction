execute in minecraft:overworld run kill @e[tag=bc_lab_armor]
execute in minecraft:overworld run fill 128 101 0 152 109 24 minecraft:air
execute in minecraft:overworld run fill 128 100 0 152 100 24 minecraft:cyan_concrete
execute in minecraft:overworld run fill 128 100 0 152 100 0 minecraft:white_concrete
execute in minecraft:overworld run fill 128 100 24 152 100 24 minecraft:white_concrete
execute in minecraft:overworld run fill 128 100 0 128 100 24 minecraft:white_concrete
execute in minecraft:overworld run fill 152 100 0 152 100 24 minecraft:white_concrete
execute in minecraft:overworld run fill 128 101 0 152 101 0 minecraft:oak_fence
execute in minecraft:overworld run fill 128 101 24 152 101 24 minecraft:oak_fence
execute in minecraft:overworld run fill 128 101 0 128 101 24 minecraft:oak_fence
execute in minecraft:overworld run fill 152 101 0 152 101 24 minecraft:oak_fence
execute in minecraft:overworld run fill 139 101 24 141 101 24 minecraft:air
execute in minecraft:overworld run setblock 129 100 1 minecraft:sea_lantern
execute in minecraft:overworld run setblock 151 100 1 minecraft:sea_lantern
execute in minecraft:overworld run setblock 129 100 23 minecraft:sea_lantern
execute in minecraft:overworld run setblock 151 100 23 minecraft:sea_lantern
execute in minecraft:overworld run setblock 140 101 2 minecraft:oak_sign[rotation=0]{front_text:{messages:['{"text": "Armor &"}','{"text": "Material Lab"}','{"text": "Region 5"}','{"text": ""}']}}
execute in minecraft:overworld run summon minecraft:armor_stand 131 101 12 {Tags:["bc_lab","bc_lab_armor"],NoGravity:1b,ShowArms:1b,ArmorItems:[{id:"minecraft:leather_boots",count:1},{id:"minecraft:leather_leggings",count:1},{id:"minecraft:leather_chestplate",count:1},{id:"minecraft:leather_helmet",count:1}]}
execute in minecraft:overworld run summon minecraft:armor_stand 135 101 12 {Tags:["bc_lab","bc_lab_armor"],NoGravity:1b,ShowArms:1b,ArmorItems:[{id:"minecraft:chainmail_boots",count:1},{id:"minecraft:chainmail_leggings",count:1},{id:"minecraft:chainmail_chestplate",count:1},{id:"minecraft:chainmail_helmet",count:1}]}
execute in minecraft:overworld run summon minecraft:armor_stand 139 101 12 {Tags:["bc_lab","bc_lab_armor"],NoGravity:1b,ShowArms:1b,ArmorItems:[{id:"minecraft:iron_boots",count:1},{id:"minecraft:iron_leggings",count:1},{id:"minecraft:iron_chestplate",count:1},{id:"minecraft:iron_helmet",count:1}]}
execute in minecraft:overworld run summon minecraft:armor_stand 143 101 12 {Tags:["bc_lab","bc_lab_armor"],NoGravity:1b,ShowArms:1b,ArmorItems:[{id:"minecraft:golden_boots",count:1},{id:"minecraft:golden_leggings",count:1},{id:"minecraft:golden_chestplate",count:1},{id:"minecraft:golden_helmet",count:1}]}
execute in minecraft:overworld run summon minecraft:armor_stand 147 101 12 {Tags:["bc_lab","bc_lab_armor"],NoGravity:1b,ShowArms:1b,ArmorItems:[{id:"minecraft:diamond_boots",count:1},{id:"minecraft:diamond_leggings",count:1},{id:"minecraft:diamond_chestplate",count:1},{id:"minecraft:diamond_helmet",count:1}]}
execute in minecraft:overworld run summon minecraft:armor_stand 151 101 12 {Tags:["bc_lab","bc_lab_armor"],NoGravity:1b,ShowArms:1b,ArmorItems:[{id:"minecraft:netherite_boots",count:1},{id:"minecraft:netherite_leggings",count:1},{id:"minecraft:netherite_chestplate",count:1},{id:"minecraft:netherite_helmet",count:1}]}
execute in minecraft:overworld run forceload remove 0 0 240 48
