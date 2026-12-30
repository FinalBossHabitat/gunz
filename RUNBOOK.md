# Gunz 상세 작업 절차

## TDM 원본 대조

[격리 서버와 원본 인덱스](docs/original/REFERENCE.md)를 따른다. 원본 변경이 없으면 tools/verify.sh가 저장된 표를 사용한다.

## 프로젝트와 실행 환경

- 이 디렉터리가 현재 개발본이다. 상위 프로젝트의 `Asset/TDM/Gunz`는 이전 사본이며 `Asset/TDM/{TDM-master,BR-main,TDM_41A,BR_5B}`는 원본 자료다. 상대 경로와 명령은 이 파일이 있는 디렉터리를 기준으로 한다.
- 대상은 Minecraft Java 26.4.1, Paper 26.4.1 빌드 94, Java 25다. 현재 서버의 전체 JDK는 `test-server/.java25`에 있다. Defold에 포함된 축소 런타임은 jdk.security.auth가 없어 Paper 시작이 실패한다.
- 진행 상태는 `test-server/logs/latest.log`와 최신 crash-reports를 먼저 확인한다. 테스트 서버는 로컬 전용 127.0.0.1이다. EULA 동의는 사용자가 직접 한다.
- Java 플러그인은 경기 상태, GUI, 총기, 로비를 관리한다. 경기 연출과 장비 지급은 `datapack/data/gunz/function`에 둔다. 커맨드 블록은 사용하지 않는다.

## 빌드와 검증

전체 검사는 `bash tools/verify.sh`로 실행한다. 아래 1~3단계와 클라이언트 검사를 수행하며 상세 출력은 `build/verify.log`에 저장한다. 서버 배포와 ZIP 생성은 별도다.

TDM 표지판·TreasureChest 목록과 블록 팩을 다시 추출할 때는 `python3 tools/import_tdm.py`를 사용한다. TDM_41A의 냉장고 텍스처는 누락되어 동일 모델의 BR_5B 텍스처를 사용한다. 일반 빌드는 저장된 입력을 쓴다.

1. `python3 tools/pack.py`로 데이터팩과 리소스팩을 생성한다.
2. `bash tools/compile.sh`로 서버의 Paper API에 맞게 컴파일하고 RulesTest, KitPackTest, ScopeTest를 실행한다.
3. `python3 tests/check.py`, `python3 tests/worlds.py`, `python3 tests/world_settings.py`, `python3 tests/installer.py`로 패키지, 실제 지형 스폰, 설정 복구, 설치 스크립트를 검사한다.
4. 서버가 종료된 상태에서 변경된 산출물을 아래 경로에 반영한다. `cmp`로 배포 파일을 대조한다.

| 빌드 파일 | 서버 경로 |
| --- | --- |
| dist/plugins/Gunz.jar | test-server/plugins/Gunz.jar |
| dist/world/datapacks/Gunz.zip | test-server/gunz_flat/datapacks/Gunz.zip |
| dist/Gunz-Resources.zip | test-server/Gunz-Resources.zip |

- `cd test-server && ./start.sh`로 실행한다. `Done`과 `로비 준비 완료`가 모두 찍히고 이후 예외가 없는지 확인한다. 플러그인 인식과 활성화는 별개다. 포트 바인딩이 제한된 환경에서는 실제 구동 검증 여부를 명시한다.
- 배포 ZIP에는 소스, 테스트, 입력 모델, 도구, 문서와 dist만 포함한다. 서버 실행 파일, JDK, 월드, 플레이어 데이터, 로그와 운영자 설정은 제외한다.

## 월드 보존과 차원 초기화

- 활성 월드는 `test-server/gunz_flat`이다. 기존 야생 `test-server/world`는 보존한다. 평지, 모험 모드, 몹 생성 차단을 유지한다.
- lobby, tdm, br은 `gunz_flat/dimensions/gunz/` 아래의 독립 차원이다. 28개 TDM 전장을 사용한다. 15번과 25번은 안전한 스폰을 찾지 못해 제외했다.
- 빌드 94의 PaperWorldLoader는 차원 폴더가 이미 있으면 `data/minecraft/world_gen_settings.dat`를 찾는다. 최초 설치에서 region만 먼저 넣으면 로딩이 실패한다. 새 서버는 README의 기본 월드 초기화 순서를 따른다.
- 기존 서버에서 설정 파일 누락 시 서버를 정지하고 `python3 tools/world_settings.py test-server/gunz_flat`을 실행한다. 같은 월드의 세 기본 차원 설정을 비교한 뒤 누락된 파일만 생성한다. 다른 월드의 시드나 지형을 덮어쓰지 않는다.
- Paper 26.4.1에서 차원별 시간 변경 전에 `World.getDefaultClock()`의 null 여부를 검사한다. 시계 없는 차원에 `setTime`을 호출하면 서버에 Done이 표시돼도 Gunz 활성화가 실패한다.
- 사격 훈련은 Paper API로 장비를 직접 지급한다. TDM·BR은 함수 실행 다음 틱에 장비 모델을 확인하고 필요할 때만 보충한다. 장비 변경 시 두 경로의 ID를 일치시키고 패키징 후 KitPackTest를 실행한다.
- 무기 설정 99개는 tools/import_weapons.py에서 일괄 가져온다. 모델을 변경하면 pack.py를 먼저 실행하고 compile.sh에서 ScopeTest 통과 여부를 확인한다. ZoomView는 26.4.1의 플레이어 능력 패킷을 사용한다. 서버 버전 변경 시 메서드와 실제 클라이언트의 시야 복원을 확인한다.

- 종이 아이템의 1인칭 조준 좌표는 tools/poses.py에서 장전된 석궁의 위치와 회전을 합성한다. 원본 좌표를 다시 덮어쓰지 않는다. tests/check.py는 92개 조준 설정의 모델 연결과 좌우 정렬을 확인한다.

## 클라이언트와 경기 검증

- `bash tools/client.sh`로 client 소스에서 dist/Gunz-FPS.jar를 만들고 실제 클라이언트의 여섯 메서드 변환을 검증한다. 26.4.1 전용 선택형 클라이언트 JVM 인수로 사용한다. 서버에 복사하지 않는다. 배포 ZIP에 client 디렉터리를 포함한다.
- 원본 재추출은 import_weapons.py, import_loot.py 순서로 한다. 384개 BR 상자와 무기 33종은 tests/worlds.py가 실제 월드와 대조한다. 훈련 종료 시 표시 엔티티가 제거되는지, 다음 경기에서 상자를 다시 쓸 수 있는지 실기 검증한다.

- 0.6.1부터 Q는 버리기 전용이다. FPS 모듈은 R 장전, G 수류탄, V 근접 공격을 사용한다. `python3 tests/fps.py`는 임시 런처 프로필로 설치를 검증한다. 사용자 런처 설정을 테스트에 사용하지 않는다. 배포 시 `python3 tools/release.py`를 실행한다.

## TDM 검증

- 무기 설정 99개, 모델 249개, 효과음 106개를 확인한다. 병과 변경 시 Rules.Kit, 로비 메뉴, tdm/kit 함수, KitPackTest의 병과와 팀별 헬멧을 함께 검사한다.
- P226 두 설정에서 조준 단발 후 2틱 유지와 시점 복귀를 확인한다. 보스전과 팀전은 두 클라이언트로 재출격, 이탈, 경기 종료 후 속성 및 점수판 복원을 별도 검증한다.

## 실행 중인 서버 업데이트

월드가 잠겨 있으면 plugins를 교체하지 않는다. 플러그인만 변경된 경우 test-server/.gunz-pending/previous.jar에 기존 JAR을 복사한 뒤 .gunz-pending/Gunz.jar에 검증한 새 JAR을 준비할 수 있다. tools/start.sh는 다음 시작 시 월드 잠금과 기존 버전을 확인하고 새 파일을 cmp로 대조한 뒤 적용한다. 이미 바뀐 플러그인은 덮어쓰지 않는다. tests/installer.py에서 잠금과 교체를 검증한다.
