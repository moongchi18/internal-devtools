package com.example.migrationtest.collector;

import com.example.migrationtest.model.QueryCase;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlCommandType;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

@Component
public class MyBatisQueryCollector {

    private final Configuration configuration;

    public MyBatisQueryCollector(org.apache.ibatis.session.SqlSessionFactory sqlSessionFactory) {
        this.configuration = sqlSessionFactory.getConfiguration();
    }

    public List<QueryCase> collectCrudStatements() {
        return configuration.getMappedStatementNames().stream()
                // MyBatis의 short name 중복 항목을 제외하고 namespace.id만 사용
                .filter(id -> id.contains("."))
                .distinct()
                .map(configuration::getMappedStatement)
                .filter(this::isCrud)
                // INSERT 내부에서 실행되는 selectKey를 독립 SQL로 중복 테스트하지 않음
                .filter(ms -> !ms.getId().contains("!selectKey"))
                .map(ms -> new QueryCase(
                        ms.getId(),
                        ms.getSqlCommandType(),
                        ms.getParameterMap().getType(),
                        ms
                ))
                .sorted(Comparator.comparing(QueryCase::statementId))
                .toList();
    }

    private boolean isCrud(MappedStatement ms) {
        SqlCommandType type = ms.getSqlCommandType();
        return type == SqlCommandType.SELECT
                || type == SqlCommandType.INSERT
                || type == SqlCommandType.UPDATE
                || type == SqlCommandType.DELETE;
    }
}
