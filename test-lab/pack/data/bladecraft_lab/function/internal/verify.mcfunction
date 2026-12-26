execute in minecraft:overworld run execute unless block 22 100 22 minecraft:red_concrete run tellraw @a {"text": "Missing block in Combat Arena", "color": "red"}
execute in minecraft:overworld run execute unless block 12 101 2 minecraft:oak_sign run tellraw @a {"text": "Missing block in Combat Arena", "color": "red"}
execute in minecraft:overworld run execute unless block 54 100 22 minecraft:orange_concrete run tellraw @a {"text": "Missing block in Animation Lab", "color": "red"}
execute in minecraft:overworld run execute unless block 44 101 2 minecraft:oak_sign run tellraw @a {"text": "Missing block in Animation Lab", "color": "red"}
execute in minecraft:overworld run execute unless block 86 100 22 minecraft:yellow_concrete run tellraw @a {"text": "Missing block in Anatomy Lab", "color": "red"}
execute in minecraft:overworld run execute unless block 76 101 2 minecraft:oak_sign run tellraw @a {"text": "Missing block in Anatomy Lab", "color": "red"}
execute in minecraft:overworld run execute unless block 118 100 22 minecraft:lime_concrete run tellraw @a {"text": "Missing block in Cutting Lab", "color": "red"}
execute in minecraft:overworld run execute unless block 108 101 2 minecraft:oak_sign run tellraw @a {"text": "Missing block in Cutting Lab", "color": "red"}
execute in minecraft:overworld run execute unless block 150 100 22 minecraft:cyan_concrete run tellraw @a {"text": "Missing block in Armor & Material Lab", "color": "red"}
execute in minecraft:overworld run execute unless block 140 101 2 minecraft:oak_sign run tellraw @a {"text": "Missing block in Armor & Material Lab", "color": "red"}
execute in minecraft:overworld run execute unless block 182 100 22 minecraft:blue_concrete run tellraw @a {"text": "Missing block in Performance Lab", "color": "red"}
execute in minecraft:overworld run execute unless block 172 101 2 minecraft:oak_sign run tellraw @a {"text": "Missing block in Performance Lab", "color": "red"}
execute in minecraft:overworld run execute unless block 214 100 22 minecraft:purple_concrete run tellraw @a {"text": "Missing block in Boss Lab", "color": "red"}
execute in minecraft:overworld run execute unless block 204 101 2 minecraft:oak_sign run tellraw @a {"text": "Missing block in Boss Lab", "color": "red"}
execute in minecraft:overworld run execute if block 22 100 22 minecraft:red_concrete if block 12 101 2 minecraft:oak_sign if block 54 100 22 minecraft:orange_concrete if block 44 101 2 minecraft:oak_sign if block 86 100 22 minecraft:yellow_concrete if block 76 101 2 minecraft:oak_sign if block 118 100 22 minecraft:lime_concrete if block 108 101 2 minecraft:oak_sign if block 150 100 22 minecraft:cyan_concrete if block 140 101 2 minecraft:oak_sign if block 182 100 22 minecraft:blue_concrete if block 172 101 2 minecraft:oak_sign if block 214 100 22 minecraft:purple_concrete if block 204 101 2 minecraft:oak_sign run tellraw @a {"text": "All seven Lab regions verified", "color": "green"}
execute in minecraft:overworld run forceload remove 0 0 240 48
