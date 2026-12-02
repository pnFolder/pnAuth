package ru.privatenull.pnauth.cluster.transport.redis;

import java.util.List;

sealed interface RespValue permits RespValue.Text, RespValue.Error, RespValue.Integer, RespValue.Array, RespValue.Null {
    record Text(String value) implements RespValue {
    }

    record Error(String value) implements RespValue {
    }

    record Integer(long value) implements RespValue {
    }

    record Array(List<RespValue> values) implements RespValue {
    }

    record Null() implements RespValue {
        static final Null INSTANCE = new Null();
    }

    default String text() {
        if (this instanceof Text text) {
            return text.value();
        }
        if (this instanceof Integer integer) {
            return Long.toString(integer.value());
        }
        throw new IllegalStateException("Redis value is not text");
    }

    default void throwIfError() {
        if (this instanceof Error error) {
            throw new IllegalStateException("Redis error: " + error.value());
        }
    }
}
