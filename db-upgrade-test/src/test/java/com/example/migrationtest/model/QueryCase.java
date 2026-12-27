package com.example.migrationtest.model;

import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlCommandType;

public record QueryCase(
        String statementId,
        SqlCommandType commandType,
        Class<?> parameterType,
        MappedStatement mappedStatement
) {
}
