# PPAS Migration SQL Compatibility Test (Java 21 / Spring Boot 4.1)

## 목적

기존 MyBatis XML Mapper에 등록된 SELECT / INSERT / UPDATE / DELETE를 PPAS 17에서 실행하여
SQL 문법, JDBC 파라미터 바인딩, TypeHandler, ResultMap 처리 중 발생하는 호환성 오류를 찾는 테스트 코드다.

업무 데이터의 정합성이나 업무 로직을 검증하는 테스트는 아니다.

## 적용 방법

1. `pom-dependencies.xml`의 설정을 기존 프로젝트 `pom.xml`에 병합한다.
2. `src/test/java` 하위 파일을 기존 프로젝트의 테스트 소스에 복사한다.
3. `application-migration-test.yml`을 프로젝트의 기존 설정 구조에 맞게 수정한다.
4. PPAS 17 테스트 DB 접속 환경변수를 지정한다.
5. `mvn -Dtest=PpasMigrationTest test` 실행.

환경변수 예시:

- `PPAS17_JDBC_URL`
- `PPAS17_DB_USERNAME`
- `PPAS17_DB_PASSWORD`
- `PPAS17_DRIVER` (기본값 org.postgresql.Driver)

## 사용자 정의 Fixture 값

`FixtureGenerator`에 다음과 같이 필드별 규칙을 등록할 수 있다.

```java
fixtureGenerator.register("useYn", "Y");
fixtureGenerator.register("userStatus", "A");
fixtureGenerator.register("tenantId", 100L);
```

이 값은 필드명 전체가 일치할 때 우선 적용된다. 필드 타입과 호환되는 값을 등록해야 한다.

## 현재 구현의 범위와 제한

- XML Mapper의 등록된 CRUD MappedStatement를 수집한다.
- 각 Statement당 Fixture 1개를 생성하고 실행한다.
- DTO의 일반 필드, 중첩 DTO, Collection, Map, 배열, 기본 자료형 및 주요 날짜/숫자 타입을 처리한다.
- Collection은 2개 요소를 생성한다.
- `@Param` 및 복수 파라미터는 Mapper 인터페이스의 메서드 시그니처를 찾아 MyBatis `ParamNameResolver`로 구성한다.
- Mapper 메서드 오버로딩, 명시적인 Map 파라미터, DTO의 복잡한 불변 객체/record, 특수 JDK 타입은 자동 생성이 제한될 수 있다.
- Fixture 생성 실패는 SQL 호환성 실패와 구분한다.
- SELECT는 결과 0건이어도 SQL 실행 자체가 성공하면 PASS다.
- INSERT/UPDATE/DELETE는 Spring 트랜잭션에서 실행 후 롤백한다.

## 매우 중요한 운영 주의사항

1. 운영 DB에 실행하지 말 것. PPAS 17 별도 검증 DB를 사용한다.
2. 롤백으로 시퀀스 증가, Autonomous Transaction, 외부 API 호출, 파일 생성 등 모든 부작용이 되돌아가는 것은 아니다.
3. Trigger가 외부 시스템이나 비트랜잭션 작업을 수행하는 테이블은 별도 검토 또는 제외가 필요하다.
4. FK, NOT NULL, CHECK, 업무 코드 제약조건 때문에 자동 Fixture DML이 실패할 수 있다. 이 경우 필드별 사용자 정의 값이나 테스트 DB 데이터 준비가 필요하다.
5. 모든 필드에 값을 채우므로 `<if test="field != null">`의 null 분기는 실행하지 않는다. 이는 A안의 의도된 범위다.
6. SQL별 실행은 한 번뿐이며, 랜덤/동적 데이터의 조합을 전수 검사하지 않는다.
7. PPAS 17 접속 드라이버, TypeHandler, MyBatis 설정은 실제 Application과 동일하게 유지해야 한다.
8. `databaseId`에 따라 SQL이 달라지는 경우 PPAS 17 프로파일에서 실제 선택된 MappedStatement가 수집되는지 확인한다.
9. 이 샘플은 공통 프레임워크의 시작점이다. 기존 프로젝트의 Mapper 스캔, 다중 DataSource, 다중 TransactionManager, 별도 SqlSessionFactory 구성에 맞춘 조정이 필요하다.

## 추천하는 1차 적용 절차

먼저 Mapper가 적은 개발 환경에서 실행하고, 아래를 확인한다.

- 전체 MappedStatement 수와 수집된 CRUD 수가 일치하는지
- 파라미터 없는 SQL과 단일 DTO SQL이 실행되는지
- `@Param` / 복수 파라미터가 의도한 값으로 바인딩되는지
- DML 실행 후 실제 데이터가 롤백되는지
- Trigger / Sequence 등 부작용이 있는 SQL을 식별했는지

이후 전체 Mapper로 확장한다.
