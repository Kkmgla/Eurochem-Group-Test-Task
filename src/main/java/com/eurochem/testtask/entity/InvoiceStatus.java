package com.eurochem.testtask.entity;

import io.jmix.core.metamodel.datatype.EnumClass;
import org.springframework.lang.Nullable;

public enum InvoiceStatus implements EnumClass<String> {

    NOT_PAID("NOT_PAID"),
    ON_APPROVAL("ON_APPROVAL"),
    PAID("PAID");

    private final String id;

    InvoiceStatus(String id) {
        this.id = id;
    }

    @Override
    public String getId() {
        return id;
    }

    @Nullable
    public static InvoiceStatus fromId(String id) {
        for (InvoiceStatus status : InvoiceStatus.values()) {
            if (status.getId().equals(id)) {
                return status;
            }
        }
        return null;
    }
}


