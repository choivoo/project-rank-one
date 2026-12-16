# Showdown 봇 대량 실행 결과 ([Gen 9 Champions] BSS Reg M-D)

These are tests of the app engine on the Showdown simulator. They are not real ranked results. Decision budget: 300 ms.

| 대전 | 판수 | 결과 | 평균 턴 | 봇 오류 |
|---|---|---|---|---|
| RankOne 대 RandomPlayerAI (시드 3001) | 50 | RankOne 41승 9패 (82%) | 10.5 | 0 |
| RankOne-A 대 RankOne-B 자체 대전 (시드 4001) | 20 | A 12승, B 8승 | 11.3 | 0 |
| 쇼케이스 자체 대전 (시드 2026, 600 ms) | 2 | A 2승 (11턴, 3턴) | - | 0 |

- 자체 대전 첫 실행에서 그래스필드를 엔진 열거형으로 바꾸지 못하는 오류가 20판 중 12번 났습니다. 오류가 난 결정은 기본 행동으로 대체됐습니다. 필드 이름 매핑을 고친 뒤 다시 실행한 결과가 위 표입니다.
- 각 판의 승자와 턴 수는 `batch-vs-random.json`, `batch-selfplay.json`에 있습니다.
- 랜덤 상대에게 진 판은 주로 상대가 능력을 올리는 기술로 자리를 잡았을 때 나왔습니다. 대표적인 경우는 스카프·안경으로 기술이 고정된 상태에서 상대가 나비춤을 쌓은 판입니다.
