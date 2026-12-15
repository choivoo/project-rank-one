# 안전한 업데이트용 APK 서명 (공개 저장소 사용)
앱 ID는 항상 com.rankone.mobile. 업데이트는 APK 해시가 아니라 동일한 서명 인증서와 증가하는 versionCode를 요구합니다.

- 공개 저장소의 소스에는 어떤 서명용 비밀값/키 파일도 커밋하지 않습니다.
- 최초 1회 사용자의 PC에서 SIGNING_SETUP.ps1로 전용 PKCS12 키를 생성하고 안전한 곳에 백업합니다. 기존 키가 있는 경우 덮어쓰지 않습니다.
- 저장소 Settings → Secrets and variables → Actions에서 암호화된 PKCS12 Base64를 RANKONE_KEYSTORE_B64, 암호를 RANKONE_KEY_PASSWORD로 등록합니다. 비밀값은 채팅/소스/이슈에 기록하지 않습니다.
- Actions → Signed update APK (stable key) → Run workflow를 실행합니다. 작업 임시 경로에서 키를 복원하고 완료 후 삭제합니다.
- apksigner가 출력하는 서명 인증서 지문을 다음 버전과 비교합니다. versionCode는 10000 + 해당 워크플로우 실행 번호로 증가합니다. 앱 ID는 유지합니다.
- 최초 업데이트용 설치부터 서명된 PROJECT_RANK_ONE_UPDATE_RC.apk를 선택합니다. 디버그 RANK_ONE_RC_SMOKE_ONLY.apk는 개발 검사에만 사용하며 release 키와 호환되지 않습니다.
- 이는 업데이트 APK로 기존 데이터를 보존하며 덮어쓰기 위한 체계입니다. 자동 다운로드/설치 서비스는 아직 없습니다.
