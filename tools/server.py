"""Create a new loopback-only Paper test directory. Does not start Java or accept EULA."""
import argparse, shutil, zipfile
from pathlib import Path
root=Path(__file__).resolve().parents[1]
parser=argparse.ArgumentParser()
parser.add_argument('paper',type=Path,help='Paper 26.4.1 server jar')
parser.add_argument('--out',type=Path,default=root/'test-server')
args=parser.parse_args()
if args.out.exists():parser.error('기존 서버는 수정하지 않습니다. --out으로 새 폴더를 지정하세요.')
if not args.paper.is_file() or not zipfile.is_zipfile(args.paper):
    parser.error('Paper 서버 JAR 경로를 확인하세요.')
with zipfile.ZipFile(args.paper) as server:
    if 'META-INF/MANIFEST.MF' not in server.namelist() or b'Main-Class:' not in server.read('META-INF/MANIFEST.MF'):
        parser.error('실행 가능한 서버 JAR이 필요합니다.')
for name in ['plugins/Gunz.jar','world/datapacks/Gunz.zip','Gunz-Resources.zip']:
    if not (root/'dist'/name).is_file():parser.error(name+' 누락')
args.out.mkdir(parents=True)
shutil.copytree(root/'dist',args.out,dirs_exist_ok=True)
shutil.copyfile(args.paper,args.out/'paper.jar')
(args.out/'server.properties').write_text('''server-ip=127.0.0.1
server-port=25565
online-mode=true
enable-command-block=false
level-name=world
max-players=16
spawn-protection=0
difficulty=peaceful
motd=Gunz 0.3 - local test
''')
from flat import configure
configure(args.out/'server.properties')
(args.out/'world').rename(args.out/'gunz_flat')
(args.out/'gunz_flat/dimensions').mkdir()
script=args.out/'start.sh'
shutil.copyfile(root/'tools/start.sh',script)
script.chmod(0o755)
print(args.out)
