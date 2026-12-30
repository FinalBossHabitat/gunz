from pathlib import Path
import sys
def configure(path):
    options={'level-name':'gunz_flat','level-type':'minecraft:flat','difficulty':'peaceful',
             'force-gamemode':'true','gamemode':'adventure','generate-structures':'false',
             'generator-settings':'{"biome":"minecraft:the_void","features":false,"lakes":false,"structure_overrides":[],"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}]}'}
    lines=path.read_text().splitlines()
    lines=[line for line in lines if line.split('=',1)[0] not in options]
    lines.extend(k+'='+v for k,v in options.items())
    path.write_text('\n'.join(lines)+'\n')
if __name__=='__main__':configure(Path(sys.argv[1])/'server.properties')
