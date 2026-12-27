# internal-devtools

## 목적

사내망에서 쓰는 개발도구를 모아 둔 프로젝트다. 도구마다 하위 프로젝트 폴더를 하나씩 둔다.

| 하위 프로젝트 | 용도 |
| --- | --- |
| [fixture-example](fixture-example/README.md) | Fixture Monkey로 파라미터 명칭에 맞는 테스트 값(휴대폰번호, 유선전화번호, 이름, IP, 고정값, 타입 기본값)을 만드는 소스코드 예시 |

- [AGENTS.md](AGENTS.md): 명령어 실행 전후와 소스코드 변경 전후에 확인할 작업 규칙
- [공통 정책](docs/common-policy.md): 사내망 정의와 모든 하위 프로젝트가 따르는 원칙
- [개발방향](docs/roadmap.md): 앞으로 만들 도구와 우선순위

```
internal-devtools/
├── README.md               전체 안내
├── AGENTS.md               작업 규칙
├── docs/                   공통 정책, 개발방향
└── fixture-example/
    ├── README.md           예시 사용법
    ├── AGENTS.md           예시 요구사항
    ├── pom.xml
    └── src/
```

## 입력값·환경변수

빌드에는 JDK 21, Maven, 사내 Nexus를 가리키는 Maven `settings.xml`이 필요하다.
도구별 입력값은 각 하위 프로젝트의 README에 있다.

## 실행방법

상위 폴더에는 실행할 것이 없다. 하위 프로젝트 폴더에서 각각 빌드하고 실행한다.

```bash
cd fixture-example
mvn -q test-compile exec:java
```

## 결과 해석

출력의 뜻은 각 하위 프로젝트 README의 "결과 해석"에 있다. 지금은 [fixture-example 결과 해석](fixture-example/README.md#결과-해석)이 있다.
