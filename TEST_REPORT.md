# 테스트 보고서 — PROJECT RANK ONE 0.1-alpha

실행 환경: Linux / OpenJDK 21 API compiler (Java 17 소스/타깃). Android SDK / Gradle 없음.

## JVM 코어 실제 실행 결과
~~~
PASS 19 seed species
PASS 48 seed moves
PASS 324 base matchups valid
PASS 4x
PASS immunity
PASS quarter
PASS alias
PASS ambiguous alias
PASS OCR observation
PASS visual reference
PASS ambiguous visual
PASS damage range
PASS damage immunity
PASS strategy ranks legal actions
PASS search no mutation
PASS simulation progressed
PASS bounded simulation
INFO outcome=승리 steps=5 turns=4
PASS selection
PASS TOTAL 18
~~~

## Java 파싱 (문법 확인만, Android 컴파일 아님)
Java syntax parsed: 7 files, 0 errors

## 데이터 가져오기 (합성 CSV 1종 fixture)
~~~
{
  "species_and_forms": 1,
  "moves": 1,
  "supported_training_effects": 1,
  "learnset_entries": 1,
  "version_group": 25,
  "skipped_ids": [],
  "champions_legal": false,
  "source": "user provided PokeAPI CSV snapshot"
}
PASS importer fixture (synthetic, not a full data import)
~~~

Manifest 및 styles XML 파싱 성공. 미실행: Gradle Android 빌드, APK 설치, 실제 장치 및 게임 화면 테스트, 전수 데이터 검증.
