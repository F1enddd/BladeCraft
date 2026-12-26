# Checks the center floor block and sign of every region.
execute unless block 12 100 12 minecraft:red_concrete run tellraw @a {"text": "Missing floor in Combat Arena", "color": "red"}
execute unless block 12 101 2 minecraft:oak_sign run tellraw @a {"text": "Missing sign in Combat Arena", "color": "red"}
execute unless block 44 100 12 minecraft:orange_concrete run tellraw @a {"text": "Missing floor in Animation Lab", "color": "red"}
execute unless block 44 101 2 minecraft:oak_sign run tellraw @a {"text": "Missing sign in Animation Lab", "color": "red"}
execute unless block 76 100 12 minecraft:yellow_concrete run tellraw @a {"text": "Missing floor in Anatomy Lab", "color": "red"}
execute unless block 76 101 2 minecraft:oak_sign run tellraw @a {"text": "Missing sign in Anatomy Lab", "color": "red"}
execute unless block 108 100 12 minecraft:lime_concrete run tellraw @a {"text": "Missing floor in Cutting Lab", "color": "red"}
execute unless block 108 101 2 minecraft:oak_sign run tellraw @a {"text": "Missing sign in Cutting Lab", "color": "red"}
execute unless block 140 100 12 minecraft:cyan_concrete run tellraw @a {"text": "Missing floor in Armor & Material Lab", "color": "red"}
execute unless block 140 101 2 minecraft:oak_sign run tellraw @a {"text": "Missing sign in Armor & Material Lab", "color": "red"}
execute unless block 172 100 12 minecraft:blue_concrete run tellraw @a {"text": "Missing floor in Performance Lab", "color": "red"}
execute unless block 172 101 2 minecraft:oak_sign run tellraw @a {"text": "Missing sign in Performance Lab", "color": "red"}
execute unless block 204 100 12 minecraft:purple_concrete run tellraw @a {"text": "Missing floor in Boss Lab", "color": "red"}
execute unless block 204 101 2 minecraft:oak_sign run tellraw @a {"text": "Missing sign in Boss Lab", "color": "red"}
execute if block 12 100 12 minecraft:red_concrete if block 12 101 2 minecraft:oak_sign if block 44 100 12 minecraft:orange_concrete if block 44 101 2 minecraft:oak_sign if block 76 100 12 minecraft:yellow_concrete if block 76 101 2 minecraft:oak_sign if block 108 100 12 minecraft:lime_concrete if block 108 101 2 minecraft:oak_sign if block 140 100 12 minecraft:cyan_concrete if block 140 101 2 minecraft:oak_sign if block 172 100 12 minecraft:blue_concrete if block 172 101 2 minecraft:oak_sign if block 204 100 12 minecraft:purple_concrete if block 204 101 2 minecraft:oak_sign run tellraw @a {"text": "All seven Lab regions verified", "color": "green"}
