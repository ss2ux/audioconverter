# Audio Converter (WAV / FLAC → MP3)

폴더를 선택하면 내부의 **WAV**와 **FLAC** 파일을 자동으로 감지하여 **320 kbps MP3**로 변환하는 Android 앱입니다.

## 주요 기능

- 폴더 선택 (SAF) 후 하위 폴더까지 재귀 스캔
- WAV / FLAC → MP3 (libmp3lame, 320 kbps CBR, 44.1 kHz, stereo)
- 출력 파일명 = 원본 파일명 (확장자만 .mp3로 변경)
- **변환이 완벽하게 성공했을 때만 원본 파일 삭제**
- 실패하거나 중단된 경우 원본 파일은 그대로 유지
- 순차 변환 (한 번에 하나씩) → 안정성 우선
- 10~15트랙 규모에 최적화

## 기술 스택

- Kotlin + Jetpack Compose + Material 3
- FFmpegKit maintained (`dev.ffmpegkit-maintained:ffmpeg-kit-audio`)
- DocumentFile (SAF)

## 빌드

```bash
./gradlew assembleDebug
```

또는 GitHub Actions에서 자동 빌드됩니다.

## 사용법

1. 앱 실행 → **변환할 폴더 선택**
2. WAV / FLAC 파일이 목록에 나타나면 **변환 시작**
3. 진행 상황을 확인하며 완료될 때까지 대기
4. 성공한 파일은 원본이 삭제되고 같은 위치에 `.mp3`가 생성됩니다.

## 주의사항

- 변환 중 앱을 강제 종료하면 진행 중이던 파일은 원본이 남을 수 있습니다.
- 같은 이름의 `.mp3`가 이미 있으면 덮어씁니다.
- FFmpegKit Audio 패키지를 사용하므로 앱 용량이 상대적으로 큽니다 (네이티브 라이브러리 포함).
