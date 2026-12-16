# 설치 및 빌드
이 저장소는 Android 프로젝트 소스입니다. APK 빌드 성공 후에만 설치하세요.

## Windows PC 또는 노트북
1. Android Studio와 Android SDK Platform 35, JDK 17을 준비합니다.
2. ZIP 압축을 새 폴더에 풉니다. settings.gradle이 있는 rankone 폴더를 Android Studio에서 엽니다.
3. Gradle 8.9와 Android Gradle Plugin 8.7.3을 사용하도록 환경을 설정하고 Gradle Sync를 진행합니다. Gradle 배포 파일과 ML Kit 의존성 다운로드를 위해 정상적인 인터넷 연결이 필요합니다.
4. Gradle 8.9가 PATH에 있다면 PowerShell에서 프로젝트 루트의 BUILD_WINDOWS.ps1을 실행하거나 다음 명령을 실행합니다.
   gradle :app:assembleDebug --no-daemon
5. 실제로 빌드가 성공하면 app/build/outputs/apk/debug/app-debug.apk가 생성됩니다.
6. 갤럭시에서 해당 APK를 설치합니다. 설치에 필요한 권한은 사용자가 직접 승인합니다. 출처가 불분명한 다른 APK는 설치하지 않습니다.
7. 기기에서 첫 실행 후 도감, 대면 분석, 연습 배틀, 회전, 화면 공유 권한의 승인/거절 및 중단을 각각 확인합니다.

## 선택: CI 빌드
공개 저장소 https://github.com/choivoo/project-rank-one 의 Actions에서 Android RC build and catalog를 실행합니다. 성공 시 테스트용 APK가 artifact로 생성됩니다. 기존 데이터 보존이 필요한 업데이트형 배포는 SIGNING_GUIDE_KR.md를 따르세요. CI 성공도 실제 기기 설치 테스트를 대신하지 않습니다.

## 참고 문서
- https://developer.android.com/media/grow/media-projection
- https://developers.google.com/ml-kit/vision/text-recognition/v2/android
- https://pokeapi.co/docs/v2

## RC3 직접 빌드
Node.js 22, Java 17, Gradle 8.9, Android SDK 35. Windows에서는 BUILD_WINDOWS.ps1로 정밀 번들 검사 및 APK 빌드. Linux: cd precision && npm ci && npm test && npm run bundle && cd .. && gradle :app:assembleDebug. 테스트 APK 서명은 고정 업데이트 키가 아니므로 나중에 정식 서명으로 처음 설치할 때 앱 데이터가 삭제될 수 있습니다.
