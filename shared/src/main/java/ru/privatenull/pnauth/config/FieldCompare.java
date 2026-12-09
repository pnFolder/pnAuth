package ru.privatenull.pnauth.config;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Objects;

/** Сравнение разделов настроек по всем полям: нужно, чтобы заметить правку файла при {@code /auth reload}. */
public final class FieldCompare {
    private FieldCompare() {
    }

    /** Как {@link #same}, но поля верхнего уровня с этими именами не сравниваются. */
    public static boolean sameExcept(Object first, Object second, String... skipped) {
        java.util.Set<String> skip = java.util.Set.of(skipped);
        for (Field field : first.getClass().getFields()) {
            if (Modifier.isStatic(field.getModifiers()) || skip.contains(field.getName())) {
                continue;
            }
            try {
                if (!same(field.get(first), field.get(second))) {
                    return false;
                }
            } catch (IllegalAccessException error) {
                throw new IllegalStateException(error);
            }
        }
        return true;
    }

    public static boolean same(Object first, Object second) {
        if (first instanceof java.util.Map<?, ?> left && second instanceof java.util.Map<?, ?> right) {
            if (!left.keySet().equals(right.keySet())) {
                return false;
            }
            for (var entry : left.entrySet()) {
                if (!same(entry.getValue(), right.get(entry.getKey()))) {
                    return false;
                }
            }
            return true;
        }
        if (first == null || second == null || !section(first.getClass())) {
            return Objects.equals(first, second);
        }
        for (Field field : first.getClass().getFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            try {
                if (!same(field.get(first), field.get(second))) {
                    return false;
                }
            } catch (IllegalAccessException error) {
                throw new IllegalStateException(error);
            }
        }
        return true;
    }

    /** Класс файла настроек или раздел внутри него. */
    private static boolean section(Class<?> type) {
        Class<?> outer = type;
        while (outer.getDeclaringClass() != null) {
            outer = outer.getDeclaringClass();
        }
        return !type.isEnum() && outer.getPackageName().equals(FieldCompare.class.getPackageName() + ".files");
    }
}
