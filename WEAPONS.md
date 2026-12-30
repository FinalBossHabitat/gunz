# 무기별 원본 효과와 이식 차이

[규칙 색인](GAME_RULES.md) · Gunz 0.8.2 · [탄창·발사·장전·배율·모델 수치 99종](WEAPONS.csv) · [현재 프로필](src/main/resources/weapons.json)

표는 원본 YAML에서 읽은 값이다. 기본 피해는 환산 전 발사체 하나 기준이며 최종 피해와 다르다. 실제 전투 계산은 [공통 규칙](GAME_RULES.md)을 따른다. 파일명은 각 플러그인의 weapons 폴더 아래에서 찾는다. [가져오기 코드](tools/import_weapons.py)가 하위 폴더를 생략해 저장한다.

## 무게와 1인칭 모션

무게는 Gunz에서 정한 조작 등급이다. [Handling.java](src/main/java/kr/gunz/Handling.java)가 99종의 등급을 지정하며 강화형은 기본형과 동일하다. 손에 든 무기만 이동 속도에 영향을 준다. 빈손, 사망, 퇴장 시 해제한다. 무기 선택 GUI에서 현재 등급과 애니메이션 시간을 확인한다.

| 무게 | 예시 | 이동 속도 감소 | 조준 전환 |
|---|---|---|---|
| 1 | P226 | 0% | 120ms |
| 2 | K7 | 3.5% | 160ms |
| 3 | HK416 | 7% | 200ms |
| 4 | M200 | 10.5% | 240ms |
| 5 | M249 | 14% | 280ms |

원본 HK416.yml의 Skin은 기본, 조준, 장전 상태를 구분한다. Scope.Shoot_Delay_After_Scope는 2틱이다. 세 모델의 자세와 사격 지연은 별개다. 원본에서 별도 전환 키프레임은 확인하지 못했다. [Motion.java](client/src/kr/gunz/client/Motion.java)는 FPS 모듈의 주 손에 한해 실제 모델의 위치·회전·크기를 보간한다. 원본 HK416의 Info.Cancel.Arm_Swing_Animation은 true다. TDM 비조준은 기본 모델을 그대로 표시하고 FPS 모듈의 추가 손 흔들림, 팔 휘두르기와 들어 올리기를 생략한다. 원본 영상과 프레임 단위의 일치는 미확인이다. 조준 중 카메라 보행 흔들림 억제와 회전 경계 처리는 유지한다. 서버의 발사 가능 시점은 기존 설정을 따른다.

## TDM 고유 탄도

근거는 WeaponMechanics의 projectiles/Bullets.yml과 Meidgun.yml이다. [Combat.Flight](src/main/java/kr/gunz/Combat.java)와 Gunz.Bullet에서 처리한다. 관통은 같은 대상에 중복 피해를 주지 않는다. 최대 횟수 외에도 발사체 수명과 사거리 제한이 적용된다.

| 무기 | 효과 | 접촉 후 속도 |
|---|---|---|
| Twilight | 최대 10회 도탄. 블록 면에서 반사하며 면 정보가 없는 대상은 역방향 처리 | 50% |
| M200, Skeleton | 대상과 유리 합계 3회 관통 | 97.5% |
| Railgun | 대상과 유리 합계 100회 관통 | 100% |
| MED-H, MED-S | 유리 64회 관통, 생명체 접촉 시 종료 | 100% |

## TDM · WeaponMechanics

기본 피해, 거리 보정, 머리 실명과 발 둔화 시간은 현재 프로필과 대조했다. 거리 보정은 거리와 피해 증감 쌍이다. 머리와 발 열의 단위는 틱이며 0은 해당 추가 효과가 없다는 뜻이다. 원본에 별도 머리 배율이 기재되지 않아도 Gunz는 1.5배를 적용한다. 폭발은 별도 피해를 1/5로 환산하고 폭심과의 거리에 따라 줄인다. Sidewinder는 중심에서 23, M79는 20이다. 폭발 시 직격 피해를 중복 적용하지 않는다. Wither Skeleton은 반경이 0이라 직격만 판정한다.

| ID | 기본 | 머리 / 발 | 거리 보정 | 추가 효과 | 원본 파일 |
|---|---|---|---|---|---|
| anticcrossbow | 110 | 20 / 20 | 6 -0, 125 -33.3 | — | AnticCrossbow.yml |
| benelli | 8 | 20 / 20 | 4 -0, 30 -3.2, 60 -6.4 | — | Benelli.yml |
| clockwork | 24 | 20 / 20 | 20 -0, 70 -8, 120 -24 | — | Clockwork.yml |
| fusileger | 48 | 20 / 20 | 10 -0, 140 -16, 280 -48 | — | Fusileger.yml |
| hk233 | 24 | 20 / 20 | 20 -0, 90 -8, 160 -24 | — | HK233.yml |
| hk416 | 22 | 20 / 20 | 16 -0, 60 -7.3, 100 -22 | — | HK416.yml |
| k7 | 22 | 20 / 20 | 10 -0, 60 -7.3, 100 -22 | — | K7.yml |
| m200 | 108 | 20 / 20 | 0 -27, 6 -0, 20 -0, 240 -36 | — | M200.yml |
| m249 | 22 | 20 / 20 | 8 -0, 50 -7.3, 120 -22 | — | M249.yml |
| m79 | 100 | 20 / 20 | 128 -0, 256 -0 | 폭발 100 반경 5.5 | M79.yml |
| med_h | 0 | 0 / 0 | — | 아군 회복 4 | MedigunH.yml |
| med_s | 0 | 0 / 0 | — | 아군 회복 8, 보호막 20 / 1200틱 | MedigunS.yml |
| megashark | 28 | 20 / 20 | 10 -0, 60 -9.33, 150 -28 | — | MegaShark.yml |
| minishark | 20 | 20 / 20 | 8 -0, 50 -6.67, 120 -20 | — | MiniShark.yml |
| p226 | 22 | 20 / 20 | 10 -0, 40 -7.33, 70 -22 | — | P226.yml |
| p30l | 26 | 20 / 20 | 10 -0, 50 -8, 90 -24 | — | P30L.yml |
| pkp | 28 | 20 / 20 | 10 -0, 60 -9.33, 150 -28 | — | PKP.yml |
| railgun | 200 | 20 / 20 | — | — | Railgun.yml |
| rsh_127 | 58 | 20 / 20 | 16 -0, 75 -19.3, 130 -55 | — | RSh-127.yml |
| scar_h | 33 | 20 / 20 | 20 -0, 100 -11, 140 -33 | — | SCAR-H.yml |
| sdmg | 30 | 20 / 20 | 20 -0, 90 -10, 160 -30 | — | SDMG.yml |
| sidewinder | 180 | 20 / 20 | 128 -0, 256 -0 | 폭발 115 반경 6 | Sidewinder.yml |
| skeleton | 95 | 20 / 20 | 0 -23.75, 6 -0, 20 -0, 240 -31.67 | — | Skeleton.yml |
| sks | 60 | 20 / 20 | 16 -0, 120 -20, 320 -60 | — | SKS.yml |
| spas_12 | 10.5 | 20 / 20 | 6 -0, 35 -4.2, 70 -8.4 | — | SPAS-12.yml |
| twilight | 35 | 20 / 20 | 20 -0, 100 -11.67, 200 -35 | — | Twilight.yml |
| ump_45 | 27 | 20 / 20 | 12 -0, 85 -9, 150 -27 | — | UMP-45.yml |
| usas_12 | 7 | 20 / 20 | 2 -0, 25 -2.8, 50 -5.6 | — | USAS-12.yml |
| vector | 27 | 20 / 20 | 10 -0, 60 -9, 100 -27 | — | Vector.yml |
| vz45 | 26 | 20 / 20 | 12 -0, 45 -10, 80 -30 | — | Vz45.yml |
| wither_skeleton | 120 | 20 / 20 | 0 -30, 6 -0, 20 -0, 240 -40 | 폭발 40 반경 0 | WitherSkeleton.yml |

MED-S는 HEAL 2와 ABSORPTION 5, MED-H는 HEAL 1이다. 현재 아군에게 즉시 회복하며 보호막은 최대 1,200틱이다. TDM P226은 원본 수직 1.02 또는 0.51에 정지 90%, 조준 시 추가 70%를 적용하고 6틱 동안 복귀한다. BR P226은 강화 반동과 2틱 유지를 사용한다. [Combat.java](src/main/java/kr/gunz/Combat.java)의 Recoil과 CombatTest가 기준이다.

### 99종 밖의 장비

- `3_Throw/Sensor.yml`은 대상 발광 200틱이다. BR Marker의 50과 구분한다.
- `8_Assassin/BoD.yml`은 수직 배율 0, 속도 4 도약 및 SPEED 10을 4틱 부여한다. Hammer와 Tachi에도 SPEED 10이 4틱 있다.
- `8_Injector/InjectorH.yml`은 HEAL 3, 5틱이고 InjectorS는 SPEED 3, 40틱이다. 위 센서·도약·주사기 효과는 미이식이다.
- [현재 보조 동작](src/main/resources/actions.json)은 Baton과 수류탄 두 가지다. 원본 전체 근접·투척 장비를 대체하지 않는다.

## BR · CrackShot

기본 피해와 활성 폭발 반경은 현재 프로필에 반영했다. Marker 발광 50틱, Railgun 실명 60틱, Taser 실명 20틱과 둔화 III 30틱, AnticCrossbow 둔화 II 60틱, GatlingLight 발사자 둔화 IV 30틱, MegaShark 발사자 둔화 II 6틱을 적용한다. TDM의 동명 총기와 구분한다. 아래 **헤드 추가량, 치명타 Chance와 추가량, 비행 틱당 보정 및 상한, 위에 열거하지 않은 상태 효과와 특효**는 원본 값이며 현재 개별 판정은 빠져 있다. 음수도 원문 부호를 유지했다. — 는 해당 항목이 없거나 비활성이라는 뜻이다. U 변형은 별도 행으로 기록한다. 폭발 배율과 상태 효과는 반경과 분리해서 읽는다.

| ID | 기본 | 헤드 추가 | Chance / 추가 | 틱당 / 상한 | 폭발·효과 | 원본 파일 |
|---|---|---|---|---|---|---|
| 44mag | 57 | 30 | 10 / -30 | -2 / — | — | 0_Pistol.yml |
| anticcrossbow | 83 | — | — | -3 / -43 | 반경 4 배율 필드 100, hit 대상 SLOW-60-2 | 14_OP.yml |
| benelli | 10 | 2 | 26 / -2 | -2 / -8 | — | 6_SG.yml |
| celebration | 60 | — | — | — | 반경 5 배율 필드 45, Super_Effective ZOMBIE-2.5,HUSK-2.5 | 14_OP.yml |
| dragunov | 39 | 15 | 10 / -7 | -2 / — | — | 2_DMR.yml |
| fusileger | 37 | 10 | 12 / -5 | -2 / — | — | 2_DMR.yml |
| g18 | 23 | 8 | 30 / -8 | -3 / — | — | 0_Pistol.yml |
| gatlinglight | 20 | — | 90 / -6 | -2 / — | shoot 자신 SLOW-30-4 | 15_Set.yml |
| groza_4 | 24 | 8 | 28 / -8 | -2 / — | — | 0_SubWeapon.yml |
| hk233 | 23 | 8 | 17 / -8 | -1 / — | — | 1_AR.yml |
| hk416 | 21 | 8 | 21 / -8 | -1 / — | — | 1_AR.yml |
| k7 | 23 | 7 | 32 / -7 | -3 / — | — | 0_SubWeapon.yml |
| m1911 | 27 | 9 | 15 / -9 | -2 / — | — | 0_Pistol.yml |
| m200 | 89 | 30 | — | -4 / -46 | — | 3_SR.yml |
| m249 | 21 | 5 | 24 / -5 | -1 / — | — | 4_LMG.yml |
| m32msgl | 160 | — | — | — | 반경 6 배율 필드 100, Super_Effective ZOMBIE-2.5,HUSK-2.5 | 5_Explosive.yml |
| m4a1 | 23 | 8 | 16 / -8 | -1 / — | — | 1_AR.yml |
| m79gl | 80 | — | — | — | 반경 4 배율 필드 140 | 5_Explosive.yml |
| m82 | 130 | 25 | — | -10 / -70 | — | 3_SR.yml |
| marker | 0 | — | — | — | hit 대상 GLOWING-50-1 | 15_Set.yml |
| megashark | 21 | 10 | 23 / -10 | -1 / — | shoot 자신 SLOW-6-2 | 4_LMG.yml |
| minishark | 19 | 5 | 30 / -5 | -1 / — | — | 4_LMG.yml |
| mk11 | 54 | 25 | 10 / -13 | -2 / — | — | 2_DMR.yml |
| mp5 | 24 | 5 | 29 / -5 | -2 / — | — | 0_SubWeapon.yml |
| onyxb | 23 | 6 | 16 / -6 | -3 / -21 | — | 6_SG.yml |
| p226 | 22 | 8 | 20 / -8 | -2 / — | — | 0_Pistol.yml |
| p30l | 33 | — | — | -1 / — | — | 15_Set.yml |
| pkp | 30 | 7 | 21 / -7 | -2 / — | — | 4_LMG.yml |
| railgun | 350 | 0 | — | — | hit 대상 BLINDNESS-60-1 | 14_OP.yml |
| scar_h | 30 | 10 | 14 / -10 | -2 / — | — | 1_AR.yml |
| skeleton | 74 | 30 | — | -4 / -39 | — | 3_SR.yml |
| sks | 45 | 20 | 8 / -10 | -3 / — | — | 2_DMR.yml |
| smawrl | 240 | — | — | — | 반경 5 배율 필드 140, Super_Effective ZOMBIE-2.5,HUSK-2.5 | 5_Explosive.yml |
| spas_12 | 17 | 3 | 29 / -3 | -3 / -16 | — | 6_SG.yml |
| striker | 11 | 2 | 29 / -2 | -2 / -9 | — | 6_SG.yml |
| supershorty | 10 | 3 | 33 / -3 | -2 / -8 | — | 0_Pistol.yml |
| sxssg | 6 | 2 | 26 / -2 | -1 / -4 | — | 6_SG.yml |
| tankgewehr | 107 | 20 | — | -8 / -57 | — | 3_SR.yml |
| taser | 20 | — | — | — | hit 대상 BLINDNESS-20-1,SLOW-30-3 | 0_Pistol.yml |
| tokarev_33 | 41 | — | — | -1 / — | — | 15_Set.yml |
| twilight | 26 | 10 | 14 / -10 | -1 / — | — | 1_AR.yml |
| ubenelli | 10 | 2 | 24 / -2 | -2 / -8 | — | 6_SG.yml |
| udragunov | 36 | 21 | 6 / -10 | -1 / — | — | 2_DMR.yml |
| ufusileger | 35 | 15 | 6 / -7 | — | — | 2_DMR.yml |
| uhk233 | 23 | 8 | 16 / -8 | -1 / — | — | 1_AR.yml |
| uhk416 | 23 | 6 | 18 / -6 | -1 / — | — | 1_AR.yml |
| um200 | 120 | 0 | — | -5 / -62 | — | 3_SR.yml |
| um249 | 21 | 7 | 21 / -7 | -1 / — | — | 4_LMG.yml |
| um4a1 | 23 | 8 | 16 / -8 | -1 / — | — | 1_AR.yml |
| um82 | 127 | 25 | — | -7 / -67 | — | 3_SR.yml |
| umk11 | 51 | 31 | 5 / -15 | -1 / — | — | 2_DMR.yml |
| ump45 | 27 | 8 | 22 / -8 | -2 / — | — | 0_SubWeapon.yml |
| uonyxb | 25 | 10 | 5 / -10 | — | — | 6_SG.yml |
| upkp | 30 | 9 | 12 / -9 | -2 / — | — | 4_LMG.yml |
| usas_12 | 13 | 3 | 36 / -3 | -3 / -11 | — | 6_SG.yml |
| uscar_h | 29 | 10 | 11 / -10 | -1 / — | — | 1_AR.yml |
| usks | 42 | 26 | 4 / -13 | -2 / — | — | 2_DMR.yml |
| usp9 | 27 | 6 | 18 / -6 | -3 / — | — | 0_Pistol.yml |
| uspas_12 | 22 | 6 | 28 / -3 | -4 / -20 | — | 6_SG.yml |
| ustriker | 11 | 2 | 24 / -2 | -2 / -9 | — | 6_SG.yml |
| usxssg | 12 | 2 | 22 / -2 | -2 / -10 | — | 6_SG.yml |
| utankgewehr | 105 | 40 | — | -6 / -55 | — | 3_SR.yml |
| utwilight | 26 | 10 | 12 / -10 | -1 / — | — | 1_AR.yml |
| uusas_12 | 15 | 3 | 28 / -3 | -3 / -13 | — | 6_SG.yml |
| uvss | 32 | 10 | 17 / -10 | -2 / — | — | 1_AR.yml |
| vector45 | 28 | 5 | 36 / -5 | -3 / — | — | 0_SubWeapon.yml |
| vss | 33 | 10 | 17 / -10 | -3 / — | — | 1_AR.yml |
| witherskeleton | 84 | 30 | — | -4 / -44 | — | 3_SR.yml |

### 이식 확인 순서

1. BR Marker의 발광, Railgun의 실명, MegaShark의 사수 둔화를 각각 대상과 사수로 나눠 검사한다. CrackShot의 표기 순서와 지속 시간은 해당 플러그인에서 실측한다.
2. 같은 거리의 몸통·머리 사격으로 음수 보너스와 비행 보정의 합산 순서를 확인한다. 현재 공통 배율과 중복 적용하지 않는다.
3. 폭발 직격과 폭심지 거리, 벽 차폐, 좀비 특효를 분리해 검증한다. 기본형과 강화형의 탄창과 효과는 해당 행의 YAML로 확인한다.
