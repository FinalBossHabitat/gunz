#!/bin/sh
set -eu
cd "$(dirname "$0")"
# Serialize launches before Paper opens latest.log, including the startup window.
already_running() {
    echo 'Gunz 월드를 이미 사용 중입니다. 기존 서버가 준비되면 localhost:25565로 접속하세요.' >&2
    echo '재시작하려면 기존 서버 콘솔에서 stop 입력 후 저장이 끝날 때까지 기다리세요.' >&2
    exit 1
}
if command -v flock >/dev/null 2>&1; then
    exec 9>>.gunz-start.lock
    flock -n 9 || already_running
fi
# Paper uses a Java FileChannel (POSIX record lock) rather than BSD flock.
# Detect servers launched manually or before this script was updated.
if [ -f gunz_flat/session.lock ] && command -v python3 >/dev/null 2>&1; then
    python3 - <<'LOCK' || already_running
import fcntl
with open('gunz_flat/session.lock','rb') as f:
    try:
        fcntl.lockf(f,fcntl.LOCK_SH | fcntl.LOCK_NB)
    except BlockingIOError:
        raise SystemExit(1)
LOCK
fi
# A staged plugin is installed only after the previous Paper instance releases its world.
if [ -f .gunz-pending/Gunz.jar ]; then
    python3 - <<'UPDATE'
from pathlib import Path
import fcntl,shutil,subprocess,zipfile
pending=Path('.gunz-pending/Gunz.jar')
live=Path('plugins/Gunz.jar')
backup=pending.with_name('previous.jar')
with open('gunz_flat/session.lock','rb') as lock:
    fcntl.lockf(lock,fcntl.LOCK_SH | fcntl.LOCK_NB)
    with zipfile.ZipFile(pending) as archive:
        if archive.testzip() or 'kr/gunz/Gunz.class' not in archive.namelist():
            raise SystemExit('Gunz 업데이트 파일 오류')
    if live.read_bytes()!=pending.read_bytes():
        if live.read_bytes()!=backup.read_bytes():
            raise SystemExit('Gunz.jar 변경 감지. .gunz-pending의 이전 버전을 확인하세요.')
        tmp=live.with_suffix('.installing')
        shutil.copy2(pending,tmp)
        subprocess.run(['cmp',pending,tmp],check=True)
        tmp.replace(live)
    subprocess.run(['cmp',pending,live],check=True)
    pending.unlink()
    print('Gunz 플러그인 업데이트 완료')
UPDATE
fi
valid_java() {
    [ -x "$1" ] && "$1" --list-modules 2>/dev/null | grep -q '^jdk.security.auth@25\.'
}
java_bin=
for candidate in "$PWD/.java25/bin/java" "${JAVA_HOME:-/nonexistent}/bin/java" "$(command -v java || true)" /usr/lib/jvm/*/bin/java; do
    if valid_java "$candidate"; then java_bin="$candidate"; break; fi
done
if [ -z "$java_bin" ]; then
    if [ "${1:-}" != --install-java ]; then
        echo 'Paper에는 jdk.security.auth가 포함된 Java 25가 필요합니다. 로컬 설치 후 실행하려면 sh start.sh --install-java 를 사용하세요.' >&2
        exit 1
    fi
    python3 - <<'PY'
import hashlib, json, re, shutil, subprocess, tarfile, tempfile
from pathlib import Path

target = Path('.java25')
if target.exists(): raise SystemExit('기존 .java25 폴더를 확인하세요.')
if not shutil.which('curl'): raise SystemExit('curl 설치가 필요합니다.')
def download(url, path):
    subprocess.run(['curl','-q','--fail','--location','--proto','=https',
        '--retry','2','--connect-timeout','15','--max-time','600',
        '--progress-bar' if path.suffix == '.gz' else '--silent',
        '--show-error','--output',str(path),url],check=True)

def package(provider,root):
    if provider=='Corretto':
        prefix='https://corretto.aws/downloads/'
        name='amazon-corretto-25-x64-linux-jdk.tar.gz'
        return prefix+'latest/'+name,prefix+'latest_sha256/'+name
    meta=root/'release.json'
    download('https://api.github.com/repos/adoptium/temurin25-binaries/releases/latest',meta)
    assets={a['name']:a['browser_download_url'] for a in json.loads(meta.read_text())['assets']}
    names=[n for n in assets if n.startswith('OpenJDK25U-jdk_x64_linux_hotspot_') and n.endswith('.tar.gz')]
    if len(names)!=1:raise ValueError('Temurin Linux x64 JDK 파일 확인 실패')
    return assets[names[0]],assets[names[0]+'.sha256.txt']

def install(provider,root):
    url,checksum=package(provider,root)
    digest=root/'checksum'
    download(checksum,digest)
    expected=digest.read_text().strip().split(' ')[0].lower()
    if not re.fullmatch('[a-f0-9]{64}',expected):raise ValueError('SHA-256 형식 오류')
    archive=root/'jdk.tar.gz'
    download(url,archive)
    with archive.open('rb') as handle:
        if hashlib.file_digest(handle,'sha256').hexdigest()!=expected:
            raise ValueError('JDK 체크섬 불일치')
    with tarfile.open(archive,'r:gz') as data:
        data.extractall(root,filter='data')
    [java]=root.glob('*/bin/java')
    modules=subprocess.check_output([java,'--list-modules'],text=True)
    if 'jdk.security.auth@25.' not in modules:raise ValueError('Java 25 모듈 확인 실패')
    java.parent.parent.rename(target)

for provider in ('Corretto','Temurin'):
    print(provider+' JDK 25 다운로드 중',flush=True)
    try:
        with tempfile.TemporaryDirectory(dir='.') as directory:
            install(provider,Path(directory))
        print('Java 25 설치 완료',flush=True)
        break
    except (OSError,ValueError,KeyError,subprocess.CalledProcessError,tarfile.TarError) as error:
        print(f'{provider} 설치 실패 · {error}',flush=True)
else:
    raise SystemExit('다운로드 실패. Java 25 JDK를 설치한 후 JAVA_HOME을 설정해 주세요.')

PY
    java_bin="$PWD/.java25/bin/java"
fi
exec "$java_bin" -Xms1G -Xmx3G -jar paper.jar --nogui
