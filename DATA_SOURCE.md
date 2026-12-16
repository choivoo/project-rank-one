# 데이터 출처 및 사용 범위
- PokéAPI / PokeAPI/pokeapi, commit 8ad646541e6b13fd4a51734ea7444bfd4da224be (2026-12-13).
- Pokémon Showdown / smogon/pokemon-showdown, Champions mod commit dd7a835cdc34cc02cbbfbc5c2e5dd6e21179ed24 (2026-12-03). 커뮤니티 관리 데이터입니다.
- 일반 도감 1~1025번 전국도감 기본 종 전수, 추가 능력치/시각 형태, 일반 기술 메타데이터. Showdown Champions 폼 및 학습 기술 후보와 매핑하고 숫자 기술 보정을 적용했습니다.
- 공식 M-D: https://news.pokemon-home.com/en/page/878.html
- 각 레코드는 커뮤니티 참전 후보 또는 일반 참조로 구분되며 시즌·폼별 공식 합법성을 완전히 검증한 것은 아닙니다. 특수 변신을 파티로 직접 선출하지 않도록 구분하며, 메가진화는 공식 규정에서 한 번 사용 가능합니다. 실제 메가진화 시뮬레이터 미구현. 거다이맥스·테라스탈은 레퍼런스 전용.
- 포켓몬 이미지/스프라이트/3D 모델은 재배포하지 않습니다.
- 라이선스: app/src/main/assets/generated/THIRD_PARTY_POKEAPI_LICENSE.txt 및 THIRD_PARTY_SHOWDOWN_LICENSE.txt.
- 생성 데이터 버전, 개수 및 매칭 누락: app/src/main/assets/generated/manifest.json.

## 1.0 RC1 효과 메타데이터
동일 PokéAPI 고정 커밋의 move_meta.csv, move_meta_stat_changes.csv, move_meta_ailments.csv, move_meta_categories.csv를 분석했습니다. tools/data에 재현용 자료를 포함하며, tools/build_move_rules.py가 보수적 모델/추정/미지원 분류를 생성합니다. 실제 Champions 효과의 공식 확인 자료는 아닙니다.

## 1.0 RC2 추가 자료
같은 PokéAPI 고정 커밋의 moves.csv, move_flags.csv, move_flag_map.csv, pokemon.csv(무게), pokemon_species.csv(성비)를 tools/data에 포함해 생성을 재현할 수 있습니다. PokéAPI에 행이 없는 8·9세대 기술의 플래그와 부가효과(예: 발꿈치찍기 혼란 30%, 3연화살 방어 하락 50%·풀죽음 30%)는 Showdown 기술 데이터 기준으로 보정했으며, 공식 Champions 자료로 검증한 값은 아닙니다.

## 정밀 계산 엔진
- @pkmn/sim@0.11.3 및 @pkmn/mods@0.11.3, MIT 공개 모듈. npm lockfile 고정, 번들에 라이선스 포함. 커뮤니티 Champions 규칙이며 공식 게임의 최신 패치와 항상 같지는 않습니다.
