# Gunz 게임 규칙 색인

비교 기준은 Gunz 0.9.0 구현과 작업 공간의 TDM-master, BR-main이다. 이 문서는 원본을 이식할 때 쓰는 대조표다. 실행 방법은 [README](README.md)에 있다.

| 찾는 내용 | 문서 | 현재 판정 위치 |
|---|---|---|
| 티켓, 시간, 보스, 병과와 재출격 | [TDM](TDM.md) | [Rules.java](src/main/java/kr/gunz/Rules.java) |
| 생존, 경계, 팀, 보급과 적 | [BR](BR.md) | [Gunz.java](src/main/java/kr/gunz/Gunz.java)의 loop, hit, check |
| 원본 무기 99종의 피해와 특수 효과 | [WEAPONS](WEAPONS.md) | [Arsenal.java](src/main/java/kr/gunz/Arsenal.java), [Combat.java](src/main/java/kr/gunz/Combat.java) |
| 전장별 원본 좌표, 변경분, 이동 장치 | [MAPS](MAPS.md) | [Hub.java](src/main/java/kr/gunz/Hub.java), [지형 검사](tests/worlds.py) |

[TDM 복원표](docs/PARITY.md) · [원본 재현 절차](docs/original/REFERENCE.md) · [독자 개선](docs/IMPROVEMENTS.md)

## 근거를 다시 찾는 방법

- 원본 경로는 Gunz에서 `../Asset/TDM/TDM-master`와 `../Asset/TDM/BR-main`이다. 각 문서에서 함수명만 적으면 해당 모드의 `playzone/datapacks/Gunzdatapack/data/gunz/functions/<이름>.mcfunction`을 뜻한다.
- 월드 좌표는 각 원본의 `playzone/region/r.<floor(X/512)>.<floor(Z/512)>.mca`에 있는 블록 엔티티의 Command 필드다. 예를 들어 TDM 초기값은 r.-1.-1.mca, BR 경계 축소는 r.-1.-2.mca에 있다. [terrain.py](tools/terrain.py)의 Reader로 원본 NBT를 읽을 수 있다. 지형만 옮긴 테스트 서버에서는 원본 명령을 찾을 수 없다.
- 원본 월드에서 비어 있지 않은 명령 567개와 1,296개를 각각 추출해 관련 명령을 대조했다. 명령의 존재만으로 전원 상태, 호출 순서, 실제 작동 빈도까지 확정할 수 없다. ‘미확인’은 추가 관찰이 필요하다는 의미다.
- 무기는 TDM의 `plugins/WeaponMechanics/weapons`, BR의 `plugins/CrackShot/weapons`를 참조한다. 같은 이름의 총도 플러그인과 효과가 다르므로 항상 tdm/ 또는 br/를 붙인다.
- ‘현재’는 코드에서 확인한 동작이다. 실기 검증은 따로 기록한다. 게임 규칙 변경 시 해당 문서의 현재 값과 테스트도 함께 갱신한다. 초기화 명령, 실행 조건, 최종 승패를 구분한다.

## 공통 전투 판정

| 항목 | 원본 근거 | Gunz 0.9.0 |
|---|---|---|
| 참가와 시작 | TDM은 대기실과 발판, BR은 game_ready와 anygamestart 사용 | 한 모드에 2~16명, 10초 카운트다운. 한 번에 한 경기. 1인 봇전과 사격 훈련은 별도 |
| 체력과 피해 | TDM jobcharacter의 기본 돌격병 체력 100. BR은 각 YAML의 Projectile_Damage와 추가 보정 사용 | TDM 일반 체력은 1/5. 두 모드의 기본 총탄 피해도 1/5로 계산한다. BR 수치 환산은 Gunz의 선택이다 |
| 부위 | TDM Damage.Head 및 Feet에 상태 효과, BR Headshot에 무기별 추가 피해 | 눈높이보다 0.22블록 낮은 곳부터 머리, 눈높이의 29% 미만은 발, 나머지는 몸통. 머리 피해 1.5배 |
| 탄도 | TDM Dropoff는 거리별 증감, BR Damage_Based_On_Flight_Time은 비행 시간 기준 | TDM 거리 보정 반영. BR 개별 시간 보정은 미이식. 무기별 관통·도탄은 WEAPONS.md 참조 |
| 팀 판정 | TDM Red/Blue 또는 Boss/Hunter, BR Red/Blue/Green/Solo | 팀전 직격은 아군 피해 없이 치료만 허용한다. BR은 개인전이다 |
| 폭발 | 원본에 직접 피해, 폭발 피해나 배율, 폭발 반경이 따로 존재 | 반경 안에서 거리별 감소와 블록 차폐를 계산한다. 지형은 보존한다 |
| 피격과 보호 | TDM potion, MED-S 설정과 BR energy는 서로 다른 체계 | TDM 선택실과 부활실은 출격 전까지 보호한다. 전장에 출격한 직후 보호 50틱. 사격하면 해제한다. 보호막을 먼저 소진하고 남은 피해를 체력에서 차감한다 |
| 장비 | 양쪽 invcon과 개별 무기 설정 | 주무기 1, 보조 2. Q로 버린 총은 같은 경기의 빈 슬롯으로 회수하며 탄약을 유지한다. 훈련은 API, 경기는 데이터팩 지급 후 누락분 보충 |
| 종료 | TDM 승패 신호와 BR winner가 각각 후속 초기화로 이어진다 | 경기 결과를 메모리에 남기고 로비로 복귀한다. 서버 재시작 후 기록은 유지되지 않는다 |

예를 들어 TDM P226의 10블록 몸통 직격은 원본 기본 22에 거리 보정 0을 더해 현재 4.4가 된다. 머리는 6.6이다. BR P226은 원본에 별도 머리 보너스와 치명타가 있으므로 이 예시를 원본 BR에 적용하지 않는다.

## 검증 구분

- 자동 검사 대상은 [규칙 테스트](src/test/java/kr/gunz/RulesTest.java), [전투 테스트](src/test/java/kr/gunz/CombatTest.java), [장비 대조](src/test/java/kr/gunz/KitPackTest.java)와 월드 검사다. 전체 명령은 `bash tools/verify.sh`이다.
- 실기 미확인 항목은 두 명 이상의 연속 경기, 효과 중첩 순서, 조준 반동 체감, 보스 사망 직후 초기화다. 원본 플러그인의 이벤트 순서와 레드스톤 신호 순서는 정적 분석만으로 결정하지 않는다.
