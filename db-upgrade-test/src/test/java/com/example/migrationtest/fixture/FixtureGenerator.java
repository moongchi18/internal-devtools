package com.example.migrationtest.fixture;

import com.navercorp.fixturemonkey.FixtureMonkey;
import org.springframework.stereotype.Component;

import java.lang.reflect.*;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class FixtureGenerator {

    private static final int MAX_DEPTH = 5;
    private static final AtomicLong SEQUENCE = new AtomicLong(10_000);

    private final FixtureMonkey fixtureMonkey = FixtureMonkey.create();

    /*
     * 공통 규칙으로 처리하기 어려운 필드만 여기에 등록한다.
     * key는 필드명, value는 실제 필드 타입과 호환되는 값이어야 한다.
     */
    private final Map<String, Object> overrides = new ConcurrentHashMap<>();

    public void register(String fieldName, Object value) {
        overrides.put(fieldName, value);
    }

    public <T> T generate(Class<T> type) {
        if (type == null || type == Object.class || type == Void.class || type == void.class) {
            throw new FixtureGenerationException("구체적인 ParameterType을 확인할 수 없습니다.");
        }

        try {
            T root = fixtureMonkey.giveMeOne(type);
            populateObject(root, type, 0, new HashSet<>());
            return root;
        } catch (FixtureGenerationException e) {
            throw e;
        } catch (Exception e) {
            throw new FixtureGenerationException(
                    "Fixture 생성 실패. type=" + type.getName(), e);
        }
    }

    private void populateObject(Object target, Class<?> type, int depth, Set<Class<?>> path)
            throws IllegalAccessException {

        if (target == null) {
            throw new FixtureGenerationException("FixtureMonkey가 객체를 생성하지 못했습니다: " + type.getName());
        }
        if (depth > MAX_DEPTH) {
            throw new FixtureGenerationException("중첩 DTO 깊이가 제한을 초과했습니다: " + type.getName());
        }
        if (!path.add(type)) {
            // 순환 참조는 기존 생성 객체를 유지한다. 무한 재귀를 방지한다.
            return;
        }

        try {
            for (Field field : getAllFields(type)) {
                if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic()) {
                    continue;
                }
                if (Modifier.isFinal(field.getModifiers())) {
                    // record/불변 객체는 FixtureMonkey가 생성한 값을 유지하되 null이면 명시적으로 실패시킨다.
                    field.setAccessible(true);
                    if (field.get(target) == null) {
                        throw new FixtureGenerationException(
                                "불변 필드에 null이 생성되었습니다. 사용자 정의 생성 규칙이 필요합니다: "
                                        + type.getName() + "." + field.getName());
                    }
                    continue;
                }

                field.setAccessible(true);
                Object value = createValue(field.getGenericType(), field.getType(),
                        field.getName(), depth + 1, path);
                if (value != null) {
                    field.set(target, value);
                }
            }
        } finally {
            path.remove(type);
        }
    }

    private Object createValue(Type genericType, Class<?> rawType, String fieldName,
                               int depth, Set<Class<?>> path) {

        if (overrides.containsKey(fieldName)) {
            Object value = overrides.get(fieldName);
            if (value == null || !wrap(rawType).isInstance(value)) {
                throw new FixtureGenerationException(
                        "사용자 정의 값의 타입이 필드 타입과 일치하지 않습니다: " + fieldName);
            }
            return value;
        }

        if (rawType == String.class || rawType == CharSequence.class) {
            return stringValue(fieldName);
        }
        if (rawType == long.class || rawType == Long.class) return SEQUENCE.incrementAndGet();
        if (rawType == int.class || rawType == Integer.class) return (int) SEQUENCE.incrementAndGet();
        if (rawType == short.class || rawType == Short.class) return (short) 10;
        if (rawType == byte.class || rawType == Byte.class) return (byte) 1;
        if (rawType == double.class || rawType == Double.class) return 10.5d;
        if (rawType == float.class || rawType == Float.class) return 10.5f;
        if (rawType == BigDecimal.class) return new BigDecimal("10000.50");
        if (rawType == BigInteger.class) return BigInteger.valueOf(10000);
        if (rawType == boolean.class || rawType == Boolean.class) return true;
        if (rawType == char.class || rawType == Character.class) return 'A';

        if (rawType == LocalDate.class) return dateValue(fieldName);
        if (rawType == LocalDateTime.class) return dateValue(fieldName).atTime(12, 0);
        if (rawType == LocalTime.class) return LocalTime.of(12, 0);
        if (rawType == OffsetDateTime.class) return dateValue(fieldName).atTime(12, 0).atOffset(ZoneOffset.UTC);
        if (rawType == Instant.class) return Instant.parse("2026-01-01T00:00:00Z");
        if (rawType == java.sql.Date.class) return java.sql.Date.valueOf(dateValue(fieldName));
        if (rawType == Timestamp.class) return Timestamp.valueOf(dateValue(fieldName).atTime(12, 0));
        if (rawType == java.util.Date.class) return java.util.Date.from(
                dateValue(fieldName).atStartOfDay(ZoneId.systemDefault()).toInstant());

        if (rawType.isEnum()) {
            Object[] constants = rawType.getEnumConstants();
            if (constants.length == 0) throw new FixtureGenerationException("상수가 없는 Enum: " + rawType.getName());
            return constants[0];
        }

        if (Optional.class.isAssignableFrom(rawType)) {
            Type elementType = typeArgument(genericType, 0);
            Class<?> elementClass = rawClass(elementType);
            return Optional.ofNullable(createValue(elementType, elementClass, fieldName, depth + 1, path));
        }

        if (rawType.isArray()) {
            Class<?> component = rawType.getComponentType();
            Object array = Array.newInstance(component, 2);
            Array.set(array, 0, createValue(component, component, fieldName, depth + 1, path));
            Array.set(array, 1, createValue(component, component, fieldName, depth + 1, path));
            return array;
        }

        if (Collection.class.isAssignableFrom(rawType)) {
            Type elementType = typeArgument(genericType, 0);
            Class<?> elementClass = rawClass(elementType);
            Collection<Object> values = newCollection(rawType);
            values.add(createValue(elementType, elementClass, fieldName, depth + 1, path));
            values.add(createValue(elementType, elementClass, fieldName, depth + 1, path));
            return values;
        }

        if (Map.class.isAssignableFrom(rawType)) {
            Type keyType = typeArgument(genericType, 0);
            Type valueType = typeArgument(genericType, 1);
            Class<?> keyClass = rawClass(keyType);
            Class<?> valueClass = rawClass(valueType);
            Map<Object, Object> values = newMap(rawType);
            Object key = keyClass == Object.class ? "TEST_KEY"
                    : createValue(keyType, keyClass, fieldName + "Key", depth + 1, path);
            Object value = valueClass == Object.class ? "TEST_VALUE"
                    : createValue(valueType, valueClass, fieldName + "Value", depth + 1, path);
            values.put(key, value);
            return values;
        }

        if (rawType == Object.class) return "TEST_VALUE";

        if (rawType.getName().startsWith("java.")) {
            throw new FixtureGenerationException(
                    "지원하지 않는 JDK 타입입니다. 필드별 사용자 정의 규칙이 필요합니다: "
                            + fieldName + " (" + rawType.getName() + ")");
        }

        if (depth >= MAX_DEPTH || path.contains(rawType)) {
            throw new FixtureGenerationException("순환 참조 또는 중첩 깊이 초과: " + rawType.getName());
        }

        try {
            Object nested = fixtureMonkey.giveMeOne(rawType);
            populateObject(nested, rawType, depth, path);
            return nested;
        } catch (Exception e) {
            throw new FixtureGenerationException(
                    "중첩 객체 생성 실패: " + fieldName + " (" + rawType.getName() + ")", e);
        }
    }

    private String stringValue(String fieldName) {
        String name = fieldName.toLowerCase(Locale.ROOT);
        if (name.contains("email")) return "migration-test@example.com";
        if (name.contains("phone") || name.contains("tel")) return "01012345678";
        if (name.endsWith("yn") || name.equals("yn") || name.startsWith("is")) return "Y";
        if (name.contains("date") || name.endsWith("dt")) return "20260101";
        if (name.endsWith("id") || name.endsWith("no") || name.endsWith("seq")) {
            return String.valueOf(SEQUENCE.incrementAndGet());
        }
        if (name.contains("name")) return "TEST_NAME";
        if (name.contains("status") || name.contains("type") || name.contains("code")) return "A";
        return "TEST_" + fieldName.toUpperCase(Locale.ROOT);
    }

    private LocalDate dateValue(String fieldName) {
        String name = fieldName.toLowerCase(Locale.ROOT);
        if (name.contains("end") || name.contains("to")) return LocalDate.of(2026, 12, 31);
        if (name.contains("start") || name.contains("from")) return LocalDate.of(2026, 1, 1);
        return LocalDate.of(2026, 6, 15);
    }

    private List<Field> getAllFields(Class<?> type) {
        List<Field> fields = new ArrayList<>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            fields.addAll(Arrays.asList(current.getDeclaredFields()));
        }
        return fields;
    }

    private Collection<Object> newCollection(Class<?> type) {
        if (type.isInterface() || Modifier.isAbstract(type.getModifiers())) {
            if (Set.class.isAssignableFrom(type)) return new LinkedHashSet<>();
            return new ArrayList<>();
        }
        try {
            @SuppressWarnings("unchecked")
            Collection<Object> result = (Collection<Object>) type.getDeclaredConstructor().newInstance();
            return result;
        } catch (Exception e) {
            throw new FixtureGenerationException("Collection 구현체 생성 실패: " + type.getName(), e);
        }
    }

    private Map<Object, Object> newMap(Class<?> type) {
        if (type.isInterface() || Modifier.isAbstract(type.getModifiers())) return new LinkedHashMap<>();
        try {
            @SuppressWarnings("unchecked")
            Map<Object, Object> result = (Map<Object, Object>) type.getDeclaredConstructor().newInstance();
            return result;
        } catch (Exception e) {
            throw new FixtureGenerationException("Map 구현체 생성 실패: " + type.getName(), e);
        }
    }

    private Type typeArgument(Type type, int index) {
        if (type instanceof ParameterizedType parameterized) {
            Type[] args = parameterized.getActualTypeArguments();
            if (args.length > index) return args[index];
        }
        return Object.class;
    }

    private Class<?> rawClass(Type type) {
        if (type instanceof Class<?> clazz) return clazz;
        if (type instanceof ParameterizedType p && p.getRawType() instanceof Class<?> clazz) return clazz;
        return Object.class;
    }

    private Class<?> wrap(Class<?> type) {
        if (!type.isPrimitive()) return type;
        if (type == long.class) return Long.class;
        if (type == int.class) return Integer.class;
        if (type == short.class) return Short.class;
        if (type == byte.class) return Byte.class;
        if (type == boolean.class) return Boolean.class;
        if (type == double.class) return Double.class;
        if (type == float.class) return Float.class;
        if (type == char.class) return Character.class;
        return type;
    }
}
