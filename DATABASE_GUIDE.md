# 데이터베이스 구조
assets/species.tsv: id, 한국어 이름, 영문 식별자, 타입, 6종족값, 특성 후보, 연습 기술 ID, availability.
assets/moves.tsv: id, 이름, 타입, P/S/X, 위력, 명중률, 우선도, PP, 간이 효과.
기본 19종/48기술 시드와 별도로 assets/generated 폴더에 전국도감 1025종, 1351 종/배틀 형태, 1579 시각 형태, 기술 메타데이터 920행 및 Champions 기술 후보 520개를 번들합니다. 실제 시즌 공식 합법성은 검증되지 않았습니다. 자세한 수치와 출처는 generated/manifest.json 및 DATA_SOURCE.md 참조.

## 전체 데이터 가져오기
사용자가 적법하게 확보한 PokeAPI CSV 스냅샷의 data/v2/csv 폴더를 사용할 수 있습니다. 출처/라이선스 확인 후 실행하세요.
  python tools/import_pokeapi_csv.py PATH_TO_CSV imported --version-group VERSION_GROUP_ID
VERSION_GROUP_ID는 데이터셋의 version_groups.csv를 확인하여 지정해야 합니다. Champions 레귤레이션 ID와 동일하다고 가정하지 않습니다.
species.tsv, moves.tsv, learnsets.tsv, manifest.json을 새로운 폴더에 생성합니다. 원본 assets는 변경하지 않습니다. manifest에는 원본 CSV의 SHA256, 집계, 누락 ID, 미검증 레귤레이션 등의 정보가 담깁니다.
가져온 데이터는 데이터 검증 후에만 APK assets에 수동 교체할 수 있습니다. 미구현 기술을 지원된 것으로 표시하지 않습니다. 기존 시드와 일치하고 효과 구현이 있는 기술만 일부 연습 효과로 연결합니다. 모든 데이터의 실제 게임 유효성 검증과 번역, 형태 ID 및 전체 이미지 데이터 연결은 후속 개발 필요.

공식 이미지, 스프라이트, 모델은 이 패키지에 포함하지 않았습니다. 사용자가 이용 허가를 받은 이미지 크롭으로 참조 특징을 등록하며 원본 자체는 저장하지 않습니다.

## 1.0 RC1 규칙 추가
전국도감 생성 후 python3 tools/build_move_rules.py 를 실행하면 기술 효과 메타데이터, 지원 범위, 훈련 기술 후보가 만들어집니다. 기존 일반 데이터와 공식 시즌 검증 여부는 그대로 구분합니다.

## 1.0 RC2
generated/move_rules.tsv는 16열입니다: id, 범위(modeled/estimate/unmodeled), 태그(x = Battle.java의 기술별 전용 처리), 상태이상, 확률, 랭크 변화, 자신 대상, 랭크 확률, 흡수/반동, 회복, 급소 랭크, 풀죽음, 최소·최대 타수, 플래그(PokéAPI move_flags: contact, sound, protect, heal, gravity, authentic 등), 대상 ID(PokéAPI move_targets). 14열 행도 계속 읽습니다.
generated/weights.tsv: 종/형태 id, 무게(kg), 성비(암컷 1/8 단위, -1 = 무성). 무게 기반 기술과 헤롱헤롱에 사용합니다.
