package com.eurochem.testtask.entity;

import io.jmix.core.metamodel.datatype.EnumClass;
import org.springframework.lang.Nullable;

public enum ProcessTaskState implements EnumClass<String> {

    OPEN("OPEN"),
    DONE("DONE"),
    CANCELLED("CANCELLED");

    private final String id;

    ProcessTaskState(String id) {
        this.id = id;
    }

    @Override
    public String getId() {
        return id;
    }

    @Nullable
    public static ProcessTaskState fromId(String id) {
        for (ProcessTaskState v : values()) {
            if (v.getId().equals(id)) {
                return v;
            }
        }
        return null;
    }
}
