package com.eurochem.testtask.service.invoice;

import io.jmix.core.DataManager;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class StageInvoiceQueries {

    private final DataManager dataManager;

    public StageInvoiceQueries(DataManager dataManager) {
        this.dataManager = dataManager;
    }

    public long countByStageId(UUID stageId) {
        if (stageId == null) {
            return 0;
        }
        return dataManager.loadValue(
                        "select count(i) from Invoice i where i.stage.id = :sid",
                        Long.class)
                .parameter("sid", stageId)
                .one();
    }
}
