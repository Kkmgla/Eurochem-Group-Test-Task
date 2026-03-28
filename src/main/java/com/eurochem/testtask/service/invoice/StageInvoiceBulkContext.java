package com.eurochem.testtask.service.invoice;

import org.springframework.stereotype.Component;

@Component
public class StageInvoiceBulkContext {

    private final ThreadLocal<Boolean> active = new ThreadLocal<>();

    public void setActive(boolean value) {
        active.set(value);
    }

    public boolean isActive() {
        return Boolean.TRUE.equals(active.get());
    }

    public void clear() {
        active.remove();
    }
}
