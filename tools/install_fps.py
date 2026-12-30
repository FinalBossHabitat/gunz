"""Add an opt-in, version-pinned Gunz profile to the official Java launcher."""
import datetime,json,os,sys,tempfile,zipfile
from pathlib import Path

def install(path,agent):
    key='gunzfps2641'
    with zipfile.ZipFile(agent) as jar:
        if b'Premain-Class: kr.gunz.client.GunzClient' not in jar.read('META-INF/MANIFEST.MF'):
            raise ValueError('Gunz-FPS.jar 확인 필요')
    original=path.read_bytes()
    data=json.loads(original)
    profiles=data['profiles']
    if key in profiles:
        if profiles[key].get('name')!='Gunz FPS 26.4.1':
            raise ValueError('기존 프로필과 ID 충돌')
        return False
    now=datetime.datetime.now(datetime.timezone.utc).isoformat(timespec='milliseconds').replace('+00:00','Z')
    argument='-javaagent:'+str(agent.resolve())
    if ' ' in argument:argument='"'+argument+'"'
    profiles[key]={'name':'Gunz FPS 26.4.1','type':'custom','created':now,'lastUsed':now,
                   'lastVersionId':'26.4.1','icon':'Furnace','javaArgs':'-Xmx4G '+argument}
    backup=path.with_name(path.name+'.gunz-'+str(datetime.datetime.now().timestamp())+'.bak')
    with backup.open('xb') as dst:
        dst.write(original)
    with tempfile.NamedTemporaryFile(dir=path.parent,delete=False) as fp:
        tmp=Path(fp.name)
        fp.write((json.dumps(data,ensure_ascii=False,indent=2)+'\n').encode())
    try:
        if path.read_bytes()!=original:raise ValueError('런처 종료 후 다시 실행하세요.')
        os.replace(tmp,path)
    finally:tmp.unlink(missing_ok=True)
    return True

if __name__=='__main__':
    if sys.argv[1:]!=['--install']:
        sys.exit('마크와 런처를 종료한 뒤 python3 tools/install_fps.py --install 로 전용 프로필을 추가하세요.')
    path=Path.home()/'.minecraft/launcher_profiles.json'
    if not path.exists():sys.exit('공식 런처 프로필 파일이 없습니다. README의 JVM 인수를 사용하세요.')
    result=install(path,Path(__file__).resolve().parents[1]/'dist/Gunz-FPS.jar')
    print('프로필 추가 완료' if result else '이미 설치되어 있습니다.')
    print('런처에서 Gunz FPS 26.4.1을 선택하세요.')
