execute as @a[tag=gz_play,tag=gz_out] at @s run playsound minecraft:block.note_block.bass master @s ~ ~ ~ 0.7 0.6
execute as @a[tag=gz_play,tag=!gz_out,tag=!gz_med,gamemode=adventure] at @s if block ~ ~-1 ~ minecraft:lime_concrete run function gunz:br/heal
execute as @a[tag=gz_play,tag=!gz_out,tag=!gz_upgrade,gamemode=adventure] at @s if block ~ ~-1 ~ minecraft:gold_block run function gunz:br/upgrade
