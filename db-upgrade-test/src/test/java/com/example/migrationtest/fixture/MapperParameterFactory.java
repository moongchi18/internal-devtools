package com.example.migrationtest.fixture;

import org.apache.ibatis.reflection.ParamNameResolver;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.Configuration;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Component
public class MapperParameterFactory {

    private final Configuration configuration;
    private final FixtureGenerator fixtureGenerator;

    public MapperParameterFactory(org.apache.ibatis.session.SqlSessionFactory sqlSessionFactory,
                                  FixtureGenerator fixtureGenerator) {
        this.configuration = sqlSessionFactory.getConfiguration();
        this.fixtureGenerator = fixtureGenerator;
    }

    public Object create(MappedStatement mappedStatement) {
        Class<?> declaredType = mappedStatement.getParameterMap().getType();
        Method mapperMethod = findMapperMethod(mappedStatement.getId());

        /*
         * Mapper 메서드 시그니처를 우선한다.
         * @Param이 붙은 단일 파라미터도 MyBatis에서는 ParamMap으로 래핑되기 때문이다.
         */
        if (mapperMethod != null) {
            Class<?>[] parameterTypes = mapperMethod.getParameterTypes();
            if (parameterTypes.length == 0) return null;

            Object[] args = new Object[parameterTypes.length];
            for (int i = 0; i < parameterTypes.length; i++) {
                Class<?> type = parameterTypes[i];
                if (Map.class.isAssignableFrom(type)) {
                    throw new UnsupportedParameterException(
                            "Mapper 메서드의 Map 파라미터는 키/값 스키마 등록이 필요합니다: "
                                    + mappedStatement.getId());
                }
                args[i] = fixtureGenerator.generate(type);
            }

            return new ParamNameResolver(configuration, mapperMethod).getNamedParams(args);
        }

        // Mapper 인터페이스를 찾을 수 없는 XML statement는 명시된 parameterType을 사용한다.
        if (declaredType == null || declaredType == Object.class
                || declaredType == Void.class || declaredType == void.class) {
            return null;
        }
        if (Map.class.isAssignableFrom(declaredType)) {
            throw new UnsupportedParameterException(
                    "Map ParameterType은 Mapper 메서드 또는 사용자 정의 Map 생성 규칙이 필요합니다: "
                            + mappedStatement.getId());
        }
        return fixtureGenerator.generate(declaredType);
    }

    private Method findMapperMethod(String statementId) {
        int separator = statementId.lastIndexOf('.');
        if (separator < 1) return null;

        String namespace = statementId.substring(0, separator);
        String methodName = statementId.substring(separator + 1);

        try {
            Class<?> mapperType = Class.forName(namespace);
            List<Method> candidates = Arrays.stream(mapperType.getMethods())
                    .filter(method -> method.getName().equals(methodName))
                    .toList();

            if (candidates.size() == 1) return candidates.getFirst();

            if (candidates.isEmpty()) return null;

            throw new UnsupportedParameterException(
                    "Mapper 메서드 오버로딩으로 파라미터 타입을 결정할 수 없습니다: " + statementId);
        } catch (ClassNotFoundException e) {
            return null;
        }
    }

    public static class UnsupportedParameterException extends RuntimeException {
        public UnsupportedParameterException(String message) {
            super(message);
        }
    }
}
