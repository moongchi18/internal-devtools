package com.example.migrationtest.executor;

import com.example.migrationtest.fixture.MapperParameterFactory;
import com.example.migrationtest.model.QueryCase;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlCommandType;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class SqlTestExecutor {

    private final SqlSessionTemplate sqlSession;
    private final TransactionTemplate transactionTemplate;
    private final MapperParameterFactory parameterFactory;

    public SqlTestExecutor(SqlSessionTemplate sqlSession,
                           PlatformTransactionManager transactionManager,
                           MapperParameterFactory parameterFactory) {
        this.sqlSession = sqlSession;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.parameterFactory = parameterFactory;
    }

    public void execute(QueryCase queryCase) {
        MappedStatement statement = queryCase.mappedStatement();

        Object parameter = parameterFactory.create(statement);

        transactionTemplate.executeWithoutResult(status -> {
            try {
                // 2차 캐시가 테스트 결과에 영향을 주지 않도록 가능한 경우 비움
                if (statement.getCache() != null) {
                    statement.getCache().clear();
                }
                sqlSession.clearCache();

                SqlCommandType commandType = statement.getSqlCommandType();
                switch (commandType) {
                    case SELECT -> sqlSession.selectList(queryCase.statementId(), parameter);
                    case INSERT -> sqlSession.insert(queryCase.statementId(), parameter);
                    case UPDATE -> sqlSession.update(queryCase.statementId(), parameter);
                    case DELETE -> sqlSession.delete(queryCase.statementId(), parameter);
                    default -> throw new IllegalStateException(
                            "지원하지 않는 SQL 유형: " + commandType);
                }

                // 성공 여부와 무관하게 DB 변경사항은 롤백
                status.setRollbackOnly();
            } catch (RuntimeException e) {
                throw new SqlCompatibilityTestException(
                        "SQL 실행 실패: " + queryCase.statementId()
                                + " / " + e.getMessage(), e);
            }
        });
    }

    public static class SqlCompatibilityTestException extends RuntimeException {
        public SqlCompatibilityTestException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
