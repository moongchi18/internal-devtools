사내망에서 사용할 개발도구

[개발이 진행되는 사내망 정의]
1. 사내 nexus를 통해 maven repository 라이브러리를 proxy 빌드할 수 있음
2. 외부 네트워크 접속 차단

[개발방향 - 우선순위]
1. DB 종류에 독립적으로 DB업그레이드 시 AI없이 자동화 테스트할 수 있는 도구(@db-upgrade-test)
2. java업그레이드 도구 (like openrewrite 또는 openrewrite 활용)
3. SpringBoot 업그레이드 도구 (like openrewrite 또는 openrewrite 활용)
4. 신규프로젝트에 활용할 프로젝트 샘플
   - REST API
     - filter / interceptor + ControllerAdvisor / aop
     - 외부 API 연동기능
     - logback