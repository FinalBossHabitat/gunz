# TDM 원본 대조 절차

기준은 ../Asset/TDM/TDM-master의 Paper 1.20.2 빌드 297과 playzone이다. 원본 폴더에서 서버를 시작하지 않는다.

- 저장된 자료는 [함수 16개와 명령 426개](data/functions.tsv), [명령이 있는 장치 567개](data/blocks.tsv), [전장](data/maps.tsv), [장비](data/items.tsv), [무기 판정](data/weapons.jsonl), [발사체](data/projectiles.jsonl)다. 장치의 방향, 자동 실행, 저장된 전원 상태를 보존한다. 레드스톤 배선 전체를 재현한 자료는 아니다.
- 원본이 바뀌면 저장소 루트에서 `python3 tools/tdm_audit.py --check`로 대조한다. 차이를 확인한 뒤 옵션 없이 실행하면 표와 결과 화면 함수 5개를 다시 만든다. 로컬 Java 25와 Paper의 SnakeYAML, Gson을 사용한다. `bash tools/verify.sh`는 원본 없이 저장된 표와 빌드 결과를 비교한다.
- Linux에서 bubblewrap과 별도 네트워크 공간을 사용할 수 있으면 `bash tools/reference.sh`로 임시 복제본을 시작한다. 첫 줄에 임시 폴더가 표시된다. 콘솔 전용이며 종료는 stop이다. 원본 프로필, 외부 채팅 연동, 기존 로그를 복사하지 않는다. 업데이트 확인은 복제본에서만 끈다. 원본 데이터팩의 진동 관련 태그 오류와 외부 인증 연결 실패가 있어 관련 동작은 미확인이다.

## 2026-12-31 원본 콘솔 관찰

game_reset은 71개 명령을 실행했다. 저장된 Red와 Blue는 15, Hunter는 30, boss와 max의 bosshp는 각각 9,527이었다. game_reset만 호출해도 9,527이 유지됐다. 초기화 장치의 10,000과 구분한다.

아래는 복제본에서만 실행한다. 두 번 모두 수동으로 다음 1초 경계에 맞췄다.

```text
function gunz:game_reset
scoreboard players set Game GameTime_m 0
scoreboard players set Game GameTime_s 1
scoreboard players set Game GameTime_t 1
function gunz:play_tdm_time
scoreboard players get Game GameTime_s
scoreboard players get Game Teamlife
scoreboard players set Game GameTime_t 1
function gunz:play_tdm_time
scoreboard players get Game GameTime_m
scoreboard players get Game GameTime_s
scoreboard players get Game Teamlife
stop
```

첫 호출은 초 0, 경기 플래그 1이다. 두 번째는 분 -1, 초 59, 경기 플래그 0이다. 실제 사람의 입력 지연이나 화면을 측정한 결과는 아니다.

## 개발본 자동 접속 검사

별도 Paper 26.4.1 서버에 세 테스트 클라이언트를 연결해 생명제, 보스전, 시간제 순으로 진행했다. 두 명은 X -4.5와 4.5로 이동하고 한 명은 중앙에 남았다. 앞 두 경기는 운영자 시작, 시간제는 오른쪽 참가자를 중앙으로 이동시켜 카운트 취소를 확인한 뒤 다시 선택해 자동 시작했다. 세 경기에서 팀 태그와 관전 모드, 오른쪽 참가자 이탈 시 경기 종료와 관전 해제를 확인했다. 승리 제목 패킷도 수신했다. 이 검사는 별도 임시 환경에서 실행했고 verify.sh에는 포함되지 않는다.
