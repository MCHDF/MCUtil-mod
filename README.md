# MCUtil-mod

Minecraft 26.3용 Fabric 모드입니다.

## 요구 사항

- JDK 25
- Minecraft 26.3, Fabric Loader 0.20.1 이상, Fabric API

## 개발

```bash
./gradlew build      # 빌드 (결과물: build/libs/)
./gradlew runClient  # 개발용 클라이언트 실행
./gradlew runServer  # 개발용 서버 실행
```

버전은 `gradle.properties`에서 관리합니다.

## 구조

- `src/main`: 서버·클라이언트 공용 코드 (`MCUtil`)
- `src/client`: 클라이언트 전용 코드 (`MCUtilClient`)
