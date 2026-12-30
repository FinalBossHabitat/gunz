"""Offline start.sh test using a simulated curl and JDK."""
import tempfile,os,subprocess,tarfile,shutil
from pathlib import Path
src=Path(__file__).resolve().parents[1]/'tools/start.sh'
for case in ['normal','fallback','invalid']:
    with tempfile.TemporaryDirectory() as tmp:
        root=Path(tmp)
        shutil.copy(src,root)
        java=root/'dummy'
        java.write_text('#!/bin/sh\nif [ "$1" = --list-modules ]; then echo jdk.security.auth@25.0; else echo "launched $*"; fi\n')
        java.chmod(0o755)
        with tarfile.open(root/'fixture.tar.gz','w:gz') as z:z.add(java,'jdk/bin/java')
        curl=root/'curl'
        curl.write_text("""#!/bin/sh
while [ "$1" != --output ]; do shift; done
case "$3" in
  *corretto.aws*) if [ "$CASE" = fallback ]; then exit 22; fi ;;
esac
case "$3" in
  *latest_sha256*|*.sha256.txt)
    if [ "$CASE" = invalid ]; then echo 000 > "$2"; else sha256sum fixture.tar.gz > "$2"; fi ;;
  *releases/latest)
    echo '{"assets":[{"name":"OpenJDK25U-jdk_x64_linux_hotspot_25.tar.gz","browser_download_url":"https://example.org/java.tar.gz"},{"name":"OpenJDK25U-jdk_x64_linux_hotspot_25.tar.gz.sha256.txt","browser_download_url":"https://example.org/java.sha256.txt"}]}' > "$2" ;;
  *.tar.gz) cp fixture.tar.gz "$2" ;;
  *) exit 44 ;;
esac
""")
        curl.chmod(0o755)
        env=dict(os.environ,PATH=tmp+':'+os.environ['PATH'],JAVA_HOME='/nonexistent',CASE=case)
        def run(*args):
            return subprocess.run(['sh','start.sh',*args],cwd=root,env=env,text=True,capture_output=True)
        test=run('--install-java')
        if case=='invalid':
            assert test.returncode and not (root/'.java25').exists(),test
        else:
            assert test.returncode==0 and 'launched' in test.stdout and '설치 완료' in test.stdout,test
            assert ('Temurin' in test.stdout)==(case=='fallback')
            assert 'launched' in run().stdout
        print(case,'OK')

# Simulate both the old Paper process and two simultaneous invocations.
import fcntl
with tempfile.TemporaryDirectory() as tmp:
    root=Path(tmp)
    shutil.copy(src,root)
    binary=root/'.java25/bin/java'
    binary.parent.mkdir(parents=True)
    binary.write_text('#!/bin/sh\nif [ "$1" = --list-modules ]; then echo jdk.security.auth@25.0; else echo launched; fi\n')
    binary.chmod(0o755)
    lock=root/'gunz_flat/session.lock'
    lock.parent.mkdir()
    lock.write_bytes(b'world')
    def launch():
        return subprocess.run(['sh','start.sh'],cwd=root,text=True,capture_output=True,timeout=5)
    import zipfile
    pending=root/'.gunz-pending/Gunz.jar'
    plugin=root/'plugins/Gunz.jar'
    plugin.parent.mkdir()
    pending.parent.mkdir()
    plugin.write_bytes(b'old')
    pending.with_name('previous.jar').write_bytes(b'old')
    with zipfile.ZipFile(pending,'w') as z:
        z.writestr('kr/gunz/Gunz.class',b'test')
    new=pending.read_bytes()
    with lock.open('r+b') as handle:
        fcntl.lockf(handle,fcntl.LOCK_EX)
        result=launch()
        assert result.returncode and 'localhost' in result.stderr and 'launched' not in result.stdout
    assert pending.exists() and plugin.read_bytes()==b'old'
    plugin.write_bytes(b'other')
    assert launch().returncode and plugin.read_bytes()==b'other'
    plugin.write_bytes(b'old')
    assert lock.read_bytes()==b'world' and 'launched' in launch().stdout
    assert not pending.exists() and plugin.read_bytes()==new
    if shutil.which('flock'):
        with (root/'.gunz-start.lock').open('a') as handle:
            fcntl.flock(handle,fcntl.LOCK_EX)
            assert 'localhost' in launch().stderr
        assert 'launched' in launch().stdout
    print('Concurrent launch blocked, unlocked world restarts OK')
