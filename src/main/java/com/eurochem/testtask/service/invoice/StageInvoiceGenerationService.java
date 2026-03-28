package com.eurochem.testtask.service.invoice;

import com.eurochem.testtask.entity.Contract;
import com.eurochem.testtask.entity.Invoice;
import com.eurochem.testtask.entity.InvoiceStatus;
import com.eurochem.testtask.entity.Stage;
import com.eurochem.testtask.service.StatusService;
import io.jmix.core.DataManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class StageInvoiceGenerationService {

    private final DataManager dataManager;
    private final StageInvoiceBulkContext bulkContext;
    private final StageInvoiceQueries stageInvoiceQueries;
    private final StatusService statusService;

    public StageInvoiceGenerationService(DataManager dataManager,
                                         StageInvoiceBulkContext bulkContext,
                                         StageInvoiceQueries stageInvoiceQueries,
                                         StatusService statusService) {
        this.dataManager = dataManager;
        this.bulkContext = bulkContext;
        this.stageInvoiceQueries = stageInvoiceQueries;
        this.statusService = statusService;
    }

    @Transactional
    public int generateInvoices(UUID stageId, int count) {
        if (stageId == null) {
            throw new IllegalArgumentException("stageId is required");
        }
        if (count <= 0) {
            throw new IllegalArgumentException("Invoice count must be positive");
        }
        if (stageInvoiceQueries.countByStageId(stageId) > 0) {
            throw new IllegalStateException(
                    "Invoices for this stage already exist; batch generation is allowed only once per stage.");
        }

        Stage stage = dataManager.load(Stage.class)
                .query("select s from Stage s join fetch s.contract join fetch s.status where s.id = :id")
                .parameter("id", stageId)
                .one();

        promoteNewStageToActiveWhenContractActive(stage);

        String st = stage.getStatus() != null ? stage.getStatus().getCode() : null;
        if (!"active".equals(st)) {
            throw new IllegalStateException(
                    "Invoices can be generated only for an active stage; activate the contract first if the stage is still \"New\".");
        }
        if (stage.getDateFrom() == null || !isStageStartDateReached(stage.getDateFrom())) {
            throw new IllegalStateException(
                    "Invoices can be generated only on or after the stage start date (calendar day)");
        }
        if (stage.getAmount() == null || stage.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Stage amount must be positive to generate invoices");
        }

        List<BigDecimal> parts = splitAmount(stage.getAmount(), count);
        verifyPartsSum(parts, stage.getAmount());

        bulkContext.setActive(true);
        try {
            for (BigDecimal part : parts) {
                Invoice inv = dataManager.create(Invoice.class);
                inv.setStage(stage);
                inv.setAmount(part);
                inv.setStatus(InvoiceStatus.NOT_PAID);
                dataManager.save(inv);
            }
        } finally {
            bulkContext.clear();
        }
        return count;
    }

    private void promoteNewStageToActiveWhenContractActive(Stage stage) {
        String st = stage.getStatus() != null ? stage.getStatus().getCode() : null;
        if (!"new".equals(st)) {
            return;
        }
        if (stage.getContract() == null || stage.getContract().getId() == null) {
            return;
        }
        Contract contract = dataManager.load(Contract.class).id(stage.getContract().getId()).one();
        if (contract.getStatus() != null && "active".equals(contract.getStatus().getCode())) {
            stage.setStatus(statusService.getRequired("active"));
            dataManager.save(stage);
        }
    }

    public static boolean isStageStartDateReached(LocalDateTime dateFrom) {
        return dateFrom != null && !LocalDate.now().isBefore(dateFrom.toLocalDate());
    }

    static List<BigDecimal> splitAmount(BigDecimal total, int n) {
        BigDecimal scaled = total.setScale(2, RoundingMode.HALF_UP);
        long totalCents = scaled.movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).longValueExact();
        long base = totalCents / n;
        long rem = totalCents % n;
        List<BigDecimal> parts = new ArrayList<>(n);
        for (int j = 0; j < n; j++) {
            long cents = base + (j < rem ? 1 : 0);
            parts.add(BigDecimal.valueOf(cents, 2));
        }
        return parts;
    }

    private static void verifyPartsSum(List<BigDecimal> parts, BigDecimal expected) {
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal p : parts) {
            sum = sum.add(p);
        }
        if (sum.setScale(2, RoundingMode.HALF_UP).compareTo(expected.setScale(2, RoundingMode.HALF_UP)) != 0) {
            throw new IllegalStateException("Internal error: split amounts do not sum to stage amount");
        }
    }
}
