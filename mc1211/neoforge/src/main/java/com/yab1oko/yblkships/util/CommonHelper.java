package com.yab1oko.yblkships.util;

import java.util.EnumMap;
import java.util.function.Function;

/** Eager registration keeps the same wood order for blocks and building stages. */
public final class CommonHelper {
    private CommonHelper() {}

    public static <E extends Enum<E>, T> EnumMap<E, T> mapOfKeys(Class<E> type, Function<E, T> register) {
        EnumMap<E, T> result = new EnumMap<>(type);
        for (E key : type.getEnumConstants()) result.put(key, register.apply(key));
        return result;
    }
}
