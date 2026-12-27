package com.example.migrationtest;

import com.example.migrationtest.collector.MyBatisQueryCollector;
import com.example.migrationtest.executor.SqlTestExecutor;
import com.example.migrationtest.fixture.FixtureGenerationException;
import com.example.migrationtest.fixture.MapperParameterFactory;
import com.example.migrationtest.model.QueryCase;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.Assumptions;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;

import java.util.stream.Stream;

@SpringBootTest
@ActiveProfiles("migration-test")
class PpasMigrationTest {

    private final MyBatisQueryCollector queryCollector;
    private final SqlTestExecutor sqlTestExecutor;

    @Autowired
    PpasMigrationTest(MyBatisQueryCollector queryCollector,
                      SqlTestExecutor sqlTestExecutor) {
        this.queryCollector = queryCollector;
        this.sqlTestExecutor = sqlTestExecutor;
    }

    @TestFactory
    Stream<DynamicTest> allMapperCrudStatementsOnPpas17() {
        return queryCollector.collectCrudStatements()
                .stream()
                .map(this::toDynamicTest);
    }

    private DynamicTest toDynamicTest(QueryCase queryCase) {
        return DynamicTest.dynamicTest(queryCase.statementId(), () -> {
            try {
                sqlTestExecutor.execute(queryCase);
                System.out.printf("[PASS] %s (%s)%n",
                        queryCase.statementId(), queryCase.commandType());
            } catch (MapperParameterFactory.UnsupportedParameterException e) {
                System.out.printf("[SKIPPED] %s : %s%n", queryCase.statementId(), e.getMessage());
                Assumptions.assumeTrue(false, e.getMessage());
            } catch (FixtureGenerationException e) {
                throw new AssertionError(
                        "[FIXTURE_GENERATION_ERROR] " + queryCase.statementId()
                                + " : " + e.getMessage(), e);
            } catch (Exception e) {
                throw new AssertionError(
                        "[SQL_EXECUTION_ERROR] " + queryCase.statementId()
                                + " : " + e.getMessage(), e);
            }
        });
    }
}
