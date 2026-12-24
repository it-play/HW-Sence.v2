# <img src="src/main/resources/static/image/hw-sence.svg" width="30" alt=""> HW-Sence

[Kotlin](https://kotlinlang.org/)과 [Vaxcer](https://vaxcer.org/)로 만든 시스템 모니터입니다.
OSHI로 약 2초마다 측정하고, 웹 서버의 메모리에 최근 5분의 기록을 보관합니다.
그래프, 글꼴, 아이콘은 모두 앱에서 제공합니다.

## 화면 살펴보기

| 화면 | 확인할 수 있는 정보 |
| --- | --- |
| 성능 | CPU 전체와 코어별 부하 이력, 메모리와 스왑, 디스크별 읽기·쓰기와 여유 공간, 네트워크별 전송량과 오류 |
| 지표 비교 | 같은 시각의 CPU, 메모리, 네트워크, 디스크 기록. 그래프에 포인터를 올리면 해당 시각의 값을 함께 표시합니다. |
| 프로세스 | CPU 또는 메모리 사용량으로 정렬한 프로세스, PID, 스레드 수 |
| 하드웨어 | CPU 모델·주파수·온도·전압, 그래픽, 팬, 배터리, 컨테이너 메모리 |

성능 화면에서 장치를 선택하세요. CPU와 메모리 화면의 상위 프로세스는 선택한 지표로 정렬됩니다.
큰 그래프에 포커스를 두고 좌우 방향키로 시각을 옮길 수 있습니다. Esc를 누르면 최신 값으로 돌아옵니다.
장치 목록의 디스크와 네트워크 수치는 양방향 합계입니다. 상세 그래프에서 방향별 값을 볼 수 있습니다.

화면은 [Kotlin 컴포넌트](src/main/kotlin/com/snowykte0426/ui/design)로 구성합니다. [공통 스타일](src/main/resources/static/css/components.css)과 [차트 렌더러](src/main/resources/static/js/chart-kit.js)는 같은 [디자인 토큰](src/main/resources/static/css/tokens.css)을 사용합니다.

## 실행하기

JDK 25 이상에서 Maven Wrapper로 테스트와 패키징을 한 번에 실행합니다.
화면을 보려면 [HW-Sence](http://localhost:18029/hw-sence/status)를 엽니다.

### macOS 및 Linux

```sh
./mvnw clean verify
java -Dvaxcer.server.host=127.0.0.1 -jar target/hw-sence.jar
```

### Windows PowerShell

```powershell
.\mvnw.cmd clean verify
java "-Dvaxcer.server.host=127.0.0.1" -jar target\hw-sence.jar
```

IntelliJ에서는 `pom.xml`을 Maven 프로젝트로 열고 프로젝트 SDK와 Maven JDK를 25로 설정합니다.
실행 클래스는 `com.snowykte0426.ApplicationKt`입니다.

### 비밀번호로 로그인하기

웹 서버를 시작할 때 `--password`로 비밀번호를 전달하면 로그인 화면이 표시됩니다. 아이디는 필요 없습니다.

```sh
java -Dvaxcer.server.host=127.0.0.1 -jar target/hw-sence.jar --password "$HW_SENCE_PASSWORD"
```

명령줄 인자는 프로세스 목록에 보일 수 있습니다. 서버에서는 실행 사용자만 읽을 수 있는 한 줄짜리 파일을 준비하고 경로를 전달하세요.

```sh
java -Dvaxcer.server.host=127.0.0.1 -jar target/hw-sence.jar --password-file /path/to/password
```

두 옵션 중 하나만 사용하세요. 빈 비밀번호나 읽을 수 없는 파일을 지정하면 시작하지 않습니다.
옵션을 생략하면 로그인 없이 열리므로 로컬에서만 사용하세요. 수집기에는 로그인 옵션이 필요 없습니다.

로그인 세션은 서버 메모리에 최대 12시간 동안 유지됩니다. 오른쪽 위 로그아웃 버튼으로 현재 세션을 종료할 수 있습니다.
서버를 재시작하면 모든 세션이 종료되며, 비밀번호 파일을 바꾼 경우에도 서버를 다시 시작해야 합니다.

## Docker에서 실제 호스트 모니터링하기

[Docker Desktop은 Linux VM 안에서 엔진을 실행합니다](https://docs.docker.com/desktop/features/networking/).
호스트의 프로세스, SSD, 센서와 RAM을 표시하려면 같은 버전의 JAR를 호스트에서 수집 모드로 실행하세요.
수집기는 포트를 열지 않고 `.hw-sence/status.json` 하나를 원자적으로 교체합니다.
[Compose](compose.yaml)는 이 디렉터리만 [읽기 전용으로 마운트](https://docs.docker.com/engine/storage/bind-mounts/)합니다.
Docker 소켓, 호스트 PID 공유, 특권 모드가 필요 없습니다.

1. **호스트** 터미널에서 위 Maven 빌드 후 아래 수집기를 실행해 둡니다. Windows에서는 PowerShell을, macOS에서는 로컬 터미널을 사용하세요. 수집기가 공유 디렉터리를 만듭니다.

   ```sh
   java -jar target/hw-sence.jar --collect .hw-sence
   ```

2. 같은 저장소의 다른 터미널에서 웹 서버를 시작합니다. 포트 18029를 쓰는 로컬 웹 서버는 먼저 종료하세요.

   ```sh
   docker compose up --build
   ```

3. 화면에 **호스트**와 실제 운영체제가 표시됩니다. 컨테이너의 cgroup 메모리 사용량과 제한은 하드웨어에서 따로 봅니다. 종료할 때는 수집기를 Ctrl+C로 멈추고 `docker compose down`을 실행합니다.

다른 위치에 마운트한다면 `HW_SENCE_HOST_FILE`에 컨테이너 내부의 JSON 파일 경로를 지정하세요. 파일 교체가 반영되도록 **상위 디렉터리**를 공유하세요.
호스트 파일을 읽을 수 없거나 시각이 15초 이상 어긋나면 경고와 마지막 값을 표시합니다. VM 수치로 자동 대체하지 않습니다.

### 컨테이너만 실행하기

로컬 JDK 없이 Docker로 빌드할 수도 있습니다. 이 경우 **Docker 환경**으로 표시되고 컨테이너에서 접근할 수 있는 프로세스와 Linux 시스템 수치만 보입니다. CPU와 RAM 총량은 컨테이너 제한과 다를 수 있습니다.

```sh
docker build -t hw-sence .
docker run --rm -p 127.0.0.1:18029:18029 hw-sence
```

## 측정 기준

- 첫 측정 직후에는 CPU 사용률과 전송 속도 계산에 필요한 두 번째 샘플을 기다립니다. 화면 갱신은 2초, 5초, 10초 중 선택하거나 일시 정지할 수 있습니다. 정지 중에도 서버는 수집합니다.
- 프로세스는 CPU와 상주 메모리 기준 각각 상위 20개를 중복 없이 표시합니다. CPU는 전체 논리 코어 용량을 100%로 봅니다. 명령줄 인수는 수집 파일에 넣지 않습니다.
- 읽기와 쓰기, 수신과 송신은 누적 바이트 차이를 실제 측정 간격으로 나눕니다. VPN과 가상 인터페이스에서 같은 통신이 중복 집계될 수 있습니다.
- macOS에서 APFS 가상 장치를 중복 합산하지 않도록 `diskutil list physical`로 실제 디스크를 식별합니다. Apple Silicon의 코어별 주파수는 기준값입니다.
- 운영체제나 하드웨어가 제공하지 않는 센서, 전압, 팬 속도 등은 `—`로 표시합니다.

## 네트워크 설정

- 기본 포트는 [application.toml](src/main/resources/application.toml)에서 설정하며 `VAXCER_SERVER_PORT`로 바꿀 수 있습니다.
- `/`, `/hw-sence/status`, `/hw-sence/status/`에서 접속할 수 있습니다. 로그인 후에는 `/hw-sence/status/`로 이동합니다. 프록시는 하위 `live`, `login`, `logout`, `static/`까지 전달하세요. 접두사를 유지하거나 제거할 수 있습니다.
- 수집 파일과 웹 화면에는 프로세스 이름, 마운트 경로, 디스크 일련번호가 포함됩니다. 외부 접속에는 비밀번호와 HTTPS를 사용하세요. 프록시에서는 원래 포트를 포함한 `Host`를 보존하고 `X-Forwarded-Proto`를 `https`로 설정하세요. 로그인 및 측정 응답은 캐시하지 마세요.

[개발자 프로필](https://github.com/snowykte0426)
