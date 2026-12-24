# <img src="src/main/resources/static/image/hw-sence.svg" width="31" alt=""> HW-Sence

[![JDK 25 이상](https://img.shields.io/badge/JDK-25%2B-075ebc?style=flat-square&logo=openjdk&logoColor=white)](https://adoptium.net/temurin/releases/?version=25)
[![Docker](https://img.shields.io/badge/Docker-1d63ed?style=flat-square&logo=docker&logoColor=white)](https://docs.docker.com/get-started/get-docker/)
[![MIT 라이선스](https://img.shields.io/badge/License-MIT-007552?style=flat-square)](LICENSE)

HW-Sence는 웹 브라우저에서 쓰는 시스템 모니터입니다.
컴퓨터가 느려졌다면 최근 5분 동안의 **CPU, 메모리, 디스크, 네트워크** 그래프를 비교하고 지금 어떤 프로그램이 자원을 많이 쓰는지 확인하세요.

[빠른 시작](#빠른-시작) · [Docker](#docker로-실행하기) · [화면 읽기](#화면-읽기) · [설정과 문제 해결](#설정과-문제-해결)

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/images/compare-dark.png">
  <img src=".github/images/compare-light.png" width="100%" alt="HW-Sence 지표 비교 화면에서 같은 1분 동안의 CPU 사용률, 메모리 사용량, 디스크 읽기와 쓰기, 네트워크 수신과 송신을 비교한 모습">
</picture>

## 빠른 시작

내 컴퓨터에서 실행하려면 [JDK 25 이상](https://adoptium.net/temurin/releases/?version=25)을 설치하고 운영체제에 맞는 두 줄을 복사해 터미널에 붙여 넣으세요.
[Docker로 실행](#docker로-실행하기)할 때는 두 번째 줄의 `jar`를 `docker` 또는 `docker-host`로 바꾸세요.

**macOS · Linux** &nbsp; [스크립트 보기](hw-sence.sh)

```sh
curl -fsSLO https://raw.githubusercontent.com/it-play/HW-Sence.v2/main/hw-sence.sh
sh hw-sence.sh jar
```

**Windows PowerShell** &nbsp; [스크립트 보기](hw-sence.ps1)

```powershell
curl.exe -fsSLO https://raw.githubusercontent.com/it-play/HW-Sence.v2/main/hw-sence.ps1
.\hw-sence.ps1 jar
```

서버가 시작되면 [**http://127.0.0.1:18029/hw-sence/status**](http://127.0.0.1:18029/hw-sence/status)를 여세요.
사용하는 동안 터미널을 열어 두고, 종료할 때 **Ctrl+C**를 누르세요.

첫 줄은 스크립트를 현재 폴더에 저장합니다. 스크립트는 실행할 때마다 `main`의 최신 소스를 받아 빌드하므로 다음부터는 **두 번째 줄만** 실행하세요.
`jar` 모드는 현재 폴더에 `hw-sence.jar`를 만들고, 같은 이름의 파일이 있으면 교체합니다.

### Docker로 실행하기

[Docker](https://docs.docker.com/get-started/get-docker/)를 켜고 위에서 받은 스크립트로 아래 명령 중 하나를 실행하세요. 두 모드 모두 [같은 주소](http://127.0.0.1:18029/hw-sence/status)에서 열립니다.

**Docker 환경**에서 보이는 Linux 시스템과 프로세스를 확인하려면 다음 명령을 사용하세요. Java 설치가 필요 없습니다.

macOS · Linux &nbsp; `sh hw-sence.sh docker`<br>
Windows &nbsp; `.\hw-sence.ps1 docker`

**실제 호스트**의 장치와 프로세스를 보려면 컴퓨터에 Java 25 이상을 설치하고 다음 명령을 사용하세요. **Ctrl+C**로 수집기와 컨테이너를 함께 종료합니다.

macOS · Linux &nbsp; `sh hw-sence.sh docker-host`<br>
Windows &nbsp; `.\hw-sence.ps1 docker-host`

<details>
<summary>다음에 다운로드와 빌드를 건너뛰려면</summary>

`jar` 모드는 실행한 폴더에 `hw-sence.jar`를 저장합니다. 다음 명령으로 저장된 버전을 바로 실행할 수 있습니다.

```sh
java "-Dvaxcer.server.host=127.0.0.1" -jar hw-sence.jar
```

Docker 환경만 보려면 로컬에 저장된 이미지를 실행하세요.

```sh
docker run --rm -p 127.0.0.1:18029:18029 hw-sence:main
```

업데이트하려면 스크립트를 다시 실행하세요. Docker 모드에서는 로컬 이미지 `hw-sence:main`을 갱신합니다.

</details>

## 화면 읽기

| 궁금한 점 | 확인하는 방법 |
| --- | --- |
| 컴퓨터가 느려진 순간에 무슨 일이 있었나요? | **지표 비교**에서 **1분 · 3분 · 5분** 중 하나를 고르고 그래프에 포인터를 올리세요. 네 그래프가 같은 시각의 값을 보여 줍니다. |
| 코어 하나에만 부하가 몰리나요? | **성능 → CPU**에서 전체 사용률과 코어별 그래프를 비교하세요. |
| 어떤 프로그램이 메모리를 많이 쓰나요? | **프로세스 → 메모리순**으로 확인하세요. **CPU순**으로 바꾸면 CPU 사용량이 큰 프로그램부터 표시됩니다. |
| 디스크 공간이 얼마나 남았나요? | **성능 → 디스크**의 **파일 시스템**에서 경로별 사용 가능 용량을 확인하세요. |
| 어떤 연결로 데이터를 주고받나요? | **성능 → 네트워크**에서 수신과 송신 속도를 나눠 보고, 아래 표에서 연결별 속도와 오류를 확인하세요. |
| CPU 온도나 팬 속도도 볼 수 있나요? | **하드웨어**에서 확인하세요. 기기나 운영체제가 제공하지 않는 값은 `—`로 표시됩니다. |

**Tab**으로 그래프를 선택하고 **← / →** 키로 측정 시각을 옮길 수 있습니다. **Esc**를 누르면 최신 값으로 돌아옵니다.
화면 갱신 간격은 **2초 · 5초 · 10초** 중에서 고를 수 있습니다. **일시 정지** 중에도 측정은 계속됩니다.

<details>
<summary>모바일 화면 보기 · CPU와 메모리</summary>

좁은 화면에서는 상단의 장치 이름을 눌러 전환하세요.

<p align="center">
  <img src=".github/images/cpu-mobile.png" width="42%" align="top" alt="다크 모드의 모바일 CPU 화면과 코어별 사용률 그래프">
  <img src=".github/images/memory-mobile.png" width="42%" align="top" alt="밝은 모드의 모바일 메모리 화면과 물리 메모리 및 스왑 사용량">
</p>

</details>

## 설정과 문제 해결

<details>
<summary>Docker에서 내 컴퓨터와 다른 운영체제나 메모리 용량이 보여요.</summary>

[Docker Desktop](https://docs.docker.com/desktop/features/networking/)은 Linux 가상 머신 안에서 동작합니다. `docker` 모드에서 보이는 CPU와 메모리 총량은 실제 컴퓨터나 개별 컨테이너의 제한과 다를 수 있습니다.

**Ctrl+C**로 종료하고 `docker-host`로 다시 실행하세요. 스크립트가 이미지에 들어 있는 수집기를 컴퓨터에서 실행하고, 측정 파일이 담긴 임시 폴더를 컨테이너에 읽기 전용으로 공유합니다. **호스트** 표시와 실제 운영체제를 확인하세요. 컨테이너 메모리 사용량과 제한은 **하드웨어**에 따로 표시됩니다.

**수집 확인 필요**가 뜨면 수집기가 실행 중인지, Docker가 임시 폴더를 읽을 수 있는지, 시스템 시각이 맞는지 확인하세요. 측정 시각이 15초 넘게 어긋나면 경고가 표시됩니다.

</details>

<details>
<summary>그래프가 비어 있거나 다른 모니터와 수치가 달라요.</summary>

- CPU 사용률과 전송 속도는 두 번 측정해야 표시됩니다. 실행 직후라면 몇 초 기다려 주세요.
- 약 2초마다 측정한 최근 5분의 기록을 메모리에 보관합니다. 서버를 다시 시작하면 이전 기록은 사라집니다.
- 프로세스 목록은 CPU 상위 20개와 메모리 상위 20개를 합친 뒤 중복을 뺍니다. CPU 사용률은 모든 논리 코어를 합쳐 100%입니다.
- 장치 목록에는 읽기와 쓰기, 수신과 송신을 각각 합산해 표시합니다. VPN을 쓰면 같은 통신이 여러 연결에 집계될 수 있습니다.

</details>

<details>
<summary>18029 포트를 이미 사용 중이에요.</summary>

실행 전에 포트를 바꾸세요. 예를 들어 macOS와 Linux에서는 `VAXCER_SERVER_PORT=18030 sh hw-sence.sh jar`를 실행합니다.
PowerShell에서는 `$env:VAXCER_SERVER_PORT = '18030'`을 입력하고 실행하세요. 브라우저 주소의 포트도 `18030`으로 바꿉니다.

</details>

<details>
<summary>비밀번호로 대시보드를 잠그고 싶어요.</summary>

빠른 시작은 내 컴퓨터의 `127.0.0.1`에서 로그인 없이 열립니다. 화면과 수집 파일에는 프로세스 이름, 디스크 일련번호, 마운트 경로가 포함될 수 있습니다.

`jar` 모드를 종료한 뒤, 본인만 읽을 수 있는 파일에 비밀번호를 한 줄로 저장하세요. 아래 예시의 `password.txt`를 그 파일의 경로로 바꿉니다.

```sh
java "-Dvaxcer.server.host=127.0.0.1" -jar hw-sence.jar --password-file "password.txt"
```

아이디 없이 비밀번호만 입력합니다. 로그인은 최대 12시간 유지되며, 오른쪽 위에서 로그아웃할 수 있습니다. 비밀번호 파일을 변경하면 서버를 다시 시작하세요. `--password`로 직접 전달한 값은 프로세스 목록에 노출될 수 있습니다.

</details>

<details>
<summary>다른 기기에서 접속하고 싶어요.</summary>

빠른 시작의 주소는 실행한 컴퓨터에서만 사용할 수 있습니다. 다른 기기에서 보려면 비밀번호를 설정하고 HTTPS를 제공하는 리버스 프록시를 통해 접속하세요.

프록시에서 `/hw-sence/status`와 하위 경로 전체를 전달하세요. 원래 요청의 포트를 포함한 `Host`를 유지하고 `X-Forwarded-Proto`를 `https`로 설정하세요. 로그인 화면과 측정값은 캐시하지 마세요.

</details>

<details>
<summary>스크립트 없이 실행하거나 Docker Compose를 쓰고 싶어요.</summary>

PowerShell에서 스크립트 실행이 차단된 경우에도 이 방법을 쓸 수 있습니다. [소스 ZIP](https://github.com/it-play/HW-Sence.v2/archive/refs/heads/main.zip)을 내려받아 압축을 풀고 `mvnw` 파일이 있는 폴더에서 터미널을 여세요.
JDK 25 이상이 설치된 상태에서 macOS와 Linux는 `sh ./mvnw package`, Windows PowerShell은 `.\mvnw.cmd package`를 실행하세요.

로컬에서 실행하려면 아래 명령을 사용하세요.

```sh
java "-Dvaxcer.server.host=127.0.0.1" -jar target/hw-sence.jar
```

[Docker Compose](compose.yaml)로 실제 호스트를 보려면 아래 수집기를 먼저 실행해 두세요.

```sh
java -jar target/hw-sence.jar --collect .hw-sence
```

같은 폴더에서 새 터미널을 열고 `docker compose up --build`를 실행하세요. 종료할 때는 `docker compose down`을 실행하고 수집기도 **Ctrl+C**로 멈추세요. `.hw-sence/status.json`에는 마지막 측정값이 남습니다.

</details>

## 원본 프로젝트와 라이선스

HW-Sence v2는 [8G4B/HW-Sence.v1](https://github.com/8G4B/HW-Sence.v1)을 기반으로 합니다.

- HW-Sence · [MIT License](LICENSE) © 2024 8G4B, © 2026 HW-Sence.v2 기여자
- [SUIT](https://github.com/sun-typeface/SUIT) 글꼴 · [SIL Open Font License 1.1](src/main/resources/static/fonts/OFL.txt)
