# 병과와 지급 위치

Y 0, Z 23의 병과 장치가 거리 2 안의 비관전자에게 태그를 지정한다. changejob은 개인, resetjob은 전체의 태그를 정리한다. [jobcharacter 1~80행](data/functions.tsv)의 일반 최대 체력과 이동 속도를 사용한다. 헬멧은 Red 모델 번호에 Blue 100, Hunter 200, Boss 300을 더한다.

| 태그 | 병과 | 체력 | 일반 속도 | 보스 속도 | Red 모델 | 상자 X 순서 Red / Blue / Hunter / Boss |
|---|---|---:|---:|---:|---:|---|
| 1 | 돌격병 | 100 | 0.15 | 0.1725 | 1 | -16 / 2 / 22 / -36 |
| 2 | 저격수 | 80 | 0.15 | 0.1725 | 3 | -14 / 4 / 24 / -34 |
| 3 | 중화기병 | 140 | 0.12 | 0.138 | 4 | -12 / 6 / 26 / -32 |
| 4 | 척탄병 | 120 | 0.135 | 0.15525 | 5 | -10 / 8 / 28 / -30 |
| 5 | 산탄병 | 100 | 0.15 | 0.1725 | 6 | -8 / 10 / 30 / -28 |
| 6 | 요원 | 80 | 0.165 | 0.18975 | 7 | -6 / 12 / 32 / -26 |
| 7 | 의무병 | 90 | 0.165 | 0.18975 | 8 | -4 / 14 / 34 / -24 |
| 8 | 암살자 | 90 | 0.18 | 0.207 | 10 | -2 / 16 / 36 / -22 |

potion에서 태그 8은 점프 강화 II, 나머지는 I을 받는다. 부활실에서 재선택과 기존 병과 출격을 구분한다. 발판별 조건은 [장치 표](data/blocks.tsv)에서 changejob과 battle_을 검색한다.

## 상자별 장비

Y 1, Z 20의 [슬롯 원본 추출값](../../src/main/resources/tdm-fixtures.json)에서 같은 이름은 한 번씩 기재했다. 빈 보스 상자 네 곳을 병과 선택 금지로 해석하지 않는다.

| 태그 | Red · Blue · Hunter | Boss |
|---|---|---|
| 1 | HK233, HK416, Clockwork, SCAR_H, P226, Vz45, RSh_127, C100, Baton | Twilight, SDMG, P226, Vz45, RSh_127, C100, Baton |
| 2 | Fusileger, SKS, Skeleton, M200, RSh_127, Sensor, C100, Baton | WitherSkeleton, Railgun, RSh_127, Sensor, C100, Baton |
| 3 | M249, PKP, P226, Vz45, C100, Baton | MiniShark, MegaShark, P226, Vz45, C100, Baton |
| 4 | M79, Sidewinder, Grenade2, Grenade3, StickyGrenade, SmokeGrenade, C100, Baton | 비어 있음 |
| 5 | SPAS_12, Benelli, USAS_12, P226, Vz45, C100, Baton | 비어 있음 |
| 6 | UMP_45, K7, Vector, P30L, RSh_127, SmokeGrenade, C100, Baton | 비어 있음 |
| 7 | MedigunH, MedigunS, P226, Vz45, C100, Baton | 비어 있음 |
| 8 | Tachi, Hammer, AnticCrossbow, Sensor, SmokeGrenade, InjectorH, InjectorS | BoD, Sensor, SmokeGrenade, InjectorH, InjectorS |
