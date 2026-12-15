# 설치 및 빌드
이 압축 파일은 APK가 아니라 Android 프로젝트 소스입니다. Android 앱으로 직접 설치할 수 없습니다.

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
포함된 .github/workflows/android-build.yml은 사용자가 관리하는 GitHub 저장소에 추가할 수 있는 빌드 예시입니다. 저장소를 생성하거나 해당 파일을 푸시하는 작업은 아직 수행되지 않았습니다. CI 역시 실제 Android 빌드 및 설치 테스트를 대신하지 않습니다.

## 참고 문서
- https://developer.android.com/media/grow/media-projection
- https://developers.google.com/ml-kit/vision/text-recognition/v2/android
- https://pokeapi.co/docs/v2
