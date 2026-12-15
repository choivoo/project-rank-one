# PROJECT RANK ONE — 0.1-alpha

목표: 썬뙈지의 무과금 싱글배틀 세계 1위 도전 지원. 독립적인 Android 전술 분석 앱 개발용 알파입니다. 이 프로젝트는 공식 제품이 아니며 실제 세계 랭킹 달성, 포켓몬 챔피언스 규칙 호환성 또는 실시간 OCR 정확도를 보장하지 않습니다.

## 제공 기능
- Kotlin/Compose 대신 현재 환경에서 검증할 수 있는 분리형 Java 17 코어와 Android 네이티브 View UI를 선택했습니다.
- 18개 타입 상성, 레벨 50 가정의 기본 데미지 범위, 스피드/우선도, 일부 상태 및 능력치 변화.
- 제한 시간 기반 단일 턴 후보 비교(상대 법적 행동 후보마다 소규모 난수 표본, 평균+최악 점수).
- 수동 6마리 등록 및 간이 선출 평가, 직접 능력치와 기술 입력.
- 자체 오프라인 AI vs AI 배틀, 턴별 이벤트, 실제 입력 기록과 연습 기록 분리.
- 사용자 확인 별명 매핑 및 사용자 제공 이미지 크롭의 차이 해시(dHash) 비교.
- Android 공식 화면 공유 권한을 사용하는 MediaProjection + 온디바이스 Korean ML Kit OCR 소스(기기 검증 전). OCR 인식 이름은 소속 미확정 후보로만 표시.
- 허용된 시스템 플로팅 HUD의 OCR 후보 표시 및 정지. 외부 앱 터치 주입 없음.
- PokeAPI CSV 스냅샷 변환기(실제 전체 데이터 미확보).

## 저장소
- app/src/main/java/com/rankone/core: JVM 독립 규칙/전략/식별 코어
- app/src/main/java/com/rankone/mobile: Android Activity 및 캡처 서비스
- app/src/main/assets: 19종 및 48기술 연습용 시드 데이터
- tools: 데이터 가져오기
- tests: 코어 테스트, Java 소스 파싱, 성능 실험, 가져오기 테스트
- .github/workflows: 사용자가 소유한 저장소에서 빌드할 수 있도록 예시 CI 포함. 이 프로젝트를 외부에 게시하지 않았습니다.

## 중요
APK 미생성. Android SDK/Gradle이 없고 다운로드가 실패했습니다. 실제 APK는 Android Studio/Gradle 환경에서 빌드 및 검증 필요. 현재 실제 화면 인식은 이름 후보만 지원하도록 작성되었으며 HP, 턴 상태, 자동 선출/조작은 연결되지 않았습니다. 자세한 범위는 KNOWN_LIMITATIONS.md 참조.
