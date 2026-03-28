package com.eurochem.testtask.entity;

import io.jmix.core.metamodel.datatype.EnumClass;
import org.springframework.lang.Nullable;

public enum ContractType implements EnumClass<String> {

    PREPAID("PREPAID"),
    POSTPAID("POSTPAID"),
    MIXED("MIXED");

    private final String id;

    ContractType(String id) {
        this.id = id;
    }

    @Override
    public String getId() {
        return id;
    }

    @Nullable
    public static ContractType fromId(String id) {
        for (ContractType type : ContractType.values()) {
            if (type.getId().equals(id)) {
                return type;
            }
        }
        return null;
    }
}


