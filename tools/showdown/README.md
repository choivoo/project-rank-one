# Pokémon Showdown 봇 브리지

앱의 Java 엔진(`Strategy.rank`)이 Pokémon Showdown 시뮬레이터에서 직접 대전합니다.

- 포맷: `[Gen 9 Champions] BSS Reg M-D` (`gen9championsbssregmd`). 싱글이고, 6마리 중 3마리를 선출하며 레벨은 50입니다. Flat Rules와 VGC Timer 규칙을 적용합니다.
- 팀: Champions 랜덤 배틀 세트를 레벨 50으로 맞추고, 같은 도구가 겹치면 바꾼 뒤 Reg M-D 검증을 통과한 6마리를 씁니다.
- RankOne 플레이어는 상대 정보를 Showdown의 **공개 로그**에서만 얻습니다.
  - 상대 HP %, 상태, 사용한 기술, 메가진화, 랭크 변화, 필드를 봅니다.
  - 아직 공개되지 않은 상대 기술은 앱의 종별 기술 후보로 채웁니다.
  - 상대 능력치는 Lv50, 개체값 31, 노력치 0으로 가정합니다.
- 결정 항목은 선출 3마리와 선봉, 기술 사용, 교체, 메가진화입니다.

## 설치와 실행

```sh
tools/showdown/setup.sh            # npm install, 마스터 소스 덮어쓰기와 esbuild 변환, Reg M-D 등록 (약 30초)
sh build_core.sh                   # build/core 생성
cd tools/showdown
RANKONE_BUDGET=600 node driver.js 2 rankone rankone ../../docs/showdown-md 2026
node driver.js 50 rankone random out 3001
```

- 인자: `driver.js <판수> <p1: rankone|random> <p2> <출력폴더> [시드]`
- 출력: `gameN.log`(Showdown 리플레이 로그), `gameN.teams.txt`, `summary.json`
- 환경 변수:
  - `RANKONE_BUDGET`: 결정당 탐색 시간(ms)
  - `RANKONE_ROOT`: 저장소 위치
  - `RANKONE_DEBUG`: 결정 입력 덤프 파일

## 결과

결과는 `docs/showdown-md/`에 있습니다.

- 쇼케이스 2판(RankOne 대 RankOne, 시드 2026)의 로그와 영상 `rankone_showdown_md_2games.mp4`
- 대량 실행 결과 요약 `batch-summary.md`: Random 상대 50판 41승(82%), 자체 대전 20판, 봇 오류 0건

## 한계

- Showdown의 Champions 모드는 커뮤니티 구현입니다. 실제 포켓몬 챔피언스와 수치·규칙이 다를 수 있습니다.
- 랜덤 세트를 쓰므로 실제 랭크전 파티 분포와 다릅니다.
- 앱 엔진은 싱글 전용 근사 모델입니다. Showdown 결과와 피해 수치가 정확히 일치하지 않습니다.
