package com.eurochem.testtask.listener;

import com.eurochem.testtask.entity.Attachment;
import com.eurochem.testtask.entity.Contract;
import com.eurochem.testtask.entity.Invoice;
import com.eurochem.testtask.entity.InvoiceStatus;
import com.eurochem.testtask.entity.Organization;
import com.eurochem.testtask.entity.ServiceCompletionCertificate;
import com.eurochem.testtask.entity.Stage;
import com.eurochem.testtask.entity.User;
import com.eurochem.testtask.service.CurrentApplicationUserService;
import com.eurochem.testtask.service.DocumentCalculationService;
import com.eurochem.testtask.service.StatusService;
import com.eurochem.testtask.service.invoice.StageInvoiceBulkContext;
import com.eurochem.testtask.service.invoice.StageInvoiceQueries;
import io.jmix.core.DataManager;
import io.jmix.core.event.EntityChangedEvent;
import io.jmix.core.event.EntitySavingEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

@Component
public class BusinessRulesListener {

    private final StatusService statusService;
    private final DocumentCalculationService calculationService;
    private final DataManager dataManager;
    private final CurrentApplicationUserService currentApplicationUserService;
    private final StageInvoiceBulkContext stageInvoiceBulkContext;
    private final StageInvoiceQueries stageInvoiceQueries;
    private final BigDecimal defaultVat;

    public BusinessRulesListener(StatusService statusService,
                                 DocumentCalculationService calculationService,
                                 DataManager dataManager,
                                 CurrentApplicationUserService currentApplicationUserService,
                                 StageInvoiceBulkContext stageInvoiceBulkContext,
                                 StageInvoiceQueries stageInvoiceQueries,
                                 @Value("${app.default-vat:20}") int defaultVat) {
        this.statusService = statusService;
        this.calculationService = calculationService;
        this.dataManager = dataManager;
        this.currentApplicationUserService = currentApplicationUserService;
        this.stageInvoiceBulkContext = stageInvoiceBulkContext;
        this.stageInvoiceQueries = stageInvoiceQueries;
        this.defaultVat = BigDecimal.valueOf(defaultVat).setScale(2, RoundingMode.HALF_UP);
    }

    @EventListener
    void onContractSaving(EntitySavingEvent<Contract> event) {
        Contract c = event.getEntity();

        if (c.getDateFrom() != null && c.getDateTo() != null && !c.getDateFrom().isBefore(c.getDateTo())) {
            throw new IllegalStateException("Contract.dateFrom must be before dateTo");
        }

        Organization rok = getRogaIKopyta();
        if (rok != null) {
            c.setPerformer(rok);
        }

        if (c.getCustomer() != null && rok != null && Objects.equals(c.getCustomer().getId(), rok.getId())) {
            throw new IllegalStateException("Contract.customer cannot be 'Рога и копыта'");
        }

        if (event.isNewEntity()) {
            if (c.getStatus() == null) {
                c.setStatus(statusService.getRequired("new"));
            }
            if (c.getNumber() == null || c.getNumber().isBlank()) {
                // Must be set before insert because DB column is NOT NULL.
                c.setNumber("C-" + System.currentTimeMillis());
            }

            if (c.getCustomerResponsible() == null) {
                currentApplicationUserService.currentUser().ifPresent(c::setCustomerResponsible);
            }
            if (c.getPerformerResponsible() == null && c.getCustomerResponsible() != null) {
                c.setPerformerResponsible(pickOtherUser(c.getCustomerResponsible()));
            }

            if (c.getCustomer() != null && Boolean.TRUE.equals(c.getCustomer().getEscapeVat())) {
                c.setVat(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            } else if (c.getVat() == null) {
                c.setVat(defaultVat);
            }
        } else {
            Contract db = dataManager.load(Contract.class).id(c.getId()).one();

            if (db.getStatus() != null && c.getStatus() != null
                    && !Objects.equals(db.getStatus().getId(), c.getStatus().getId())) {
                String from = db.getStatus().getCode();
                String to = c.getStatus().getCode();
                if (!isAllowedContractStatusTransition(from, to)) {
                    throw new IllegalStateException("Contract.status transition is not allowed: " + from + " -> " + to);
                }
                if ("active".equals(to) && c.getSignedDate() == null) {
                    c.setSignedDate(LocalDateTime.now());
                }
            }

            // customer can be changed only while status is "new"
            String statusCode = db.getStatus() != null ? db.getStatus().getCode() : null;
            if (db.getCustomer() != null && c.getCustomer() != null
                    && !Objects.equals(db.getCustomer().getId(), c.getCustomer().getId())
                    && !"new".equals(statusCode)) {
                throw new IllegalStateException("Contract.customer can be changed only in status 'new'");
            }

            if (db.getPerformer() != null && c.getPerformer() != null
                    && !Objects.equals(db.getPerformer().getId(), c.getPerformer().getId())) {
                throw new IllegalStateException("Contract.performer is immutable");
            }
            if (!Objects.equals(db.getNumber(), c.getNumber())) {
                throw new IllegalStateException("Contract.number is immutable");
            }
            if (!Objects.equals(db.getVat(), c.getVat())) {
                throw new IllegalStateException("Contract.vat is immutable");
            }
            if (db.getCustomerResponsible() != null && c.getCustomerResponsible() != null
                    && !Objects.equals(db.getCustomerResponsible().getId(), c.getCustomerResponsible().getId())) {
                throw new IllegalStateException("Contract.customerResponsible is immutable");
            }
            if (db.getPerformerResponsible() != null && c.getPerformerResponsible() != null
                    && !Objects.equals(db.getPerformerResponsible().getId(), c.getPerformerResponsible().getId())) {
                throw new IllegalStateException("Contract.performerResponsible is immutable");
            }
        }

        if (c.getCustomerResponsible() != null && c.getPerformerResponsible() != null
                && Objects.equals(c.getCustomerResponsible().getId(), c.getPerformerResponsible().getId())) {
            throw new IllegalStateException("Contract.performerResponsible must be different from customerResponsible");
        }

        if (c.getVat() != null) {
            if (c.getVat().compareTo(BigDecimal.ZERO) < 0 || c.getVat().compareTo(BigDecimal.valueOf(90)) > 0) {
                throw new IllegalStateException("Contract.vat must be in range 0..90");
            }
        }

        if (calculationService.canCalculate(c.getAmount(), c.getVat())) {
            c.setTotalAmount(calculationService.calculateTotalAmount(c.getAmount(), c.getVat()));
        }
    }

    @EventListener
    void onStageSaving(EntitySavingEvent<Stage> event) {
        Stage s = event.getEntity();

        if (event.isNewEntity() && s.getStatus() == null) {
            s.setStatus(statusService.getRequired("new"));
        }

        if (s.getContract() != null && s.getContract().getVat() != null) {
            s.setVat(s.getContract().getVat());
        }

        if (s.getContract() != null && s.getContract().getId() != null
                && s.getStatus() != null && "new".equals(s.getStatus().getCode())) {
            Contract contract = dataManager.load(Contract.class).id(s.getContract().getId()).one();
            if (contract.getStatus() != null && "active".equals(contract.getStatus().getCode())) {
                s.setStatus(statusService.getRequired("active"));
            }
        }

        if (calculationService.canCalculate(s.getAmount(), s.getVat())) {
            s.setTotalAmount(calculationService.calculateTotalAmount(s.getAmount(), s.getVat()));
        }
    }

    @EventListener
    void onInvoiceSaving(EntitySavingEvent<Invoice> event) {
        Invoice i = event.getEntity();

        if (event.isNewEntity() && i.getStage() != null && i.getStage().getId() != null) {
            long existing = stageInvoiceQueries.countByStageId(i.getStage().getId());
            if (existing > 0 && !stageInvoiceBulkContext.isActive()) {
                throw new IllegalStateException(
                        "This stage already has invoices. Add invoices only via the stage batch action, "
                                + "and only once per stage.");
            }
        }

        if (event.isNewEntity() && i.getStatus() == null) {
            i.setStatus(InvoiceStatus.NOT_PAID);
        }

        if (i.getStage() != null) {
            if (i.getStage().getVat() != null) {
                i.setVat(i.getStage().getVat());
            }
            if (i.getStage().getName() != null && (event.isNewEntity() || i.getDescription() == null)) {
                i.setDescription(calculationService.invoiceDescription(i.getStage().getName()));
            }
            if (event.isNewEntity() && i.getAmount() == null && i.getStage().getAmount() != null) {
                i.setAmount(i.getStage().getAmount());
            }
        }

        if (event.isNewEntity()) {
            if (i.getNumber() == null) {
                i.setNumber(nextInvoiceNumberWithinContract(i));
            }
        } else {
            Invoice db = dataManager.load(Invoice.class).id(i.getId()).one();
            // UI might send nulls for read-only fields; keep persisted values.
            if (i.getAmount() == null) {
                i.setAmount(db.getAmount());
            }
            if (i.getVat() == null) {
                i.setVat(db.getVat());
            }
            if (i.getDescription() == null) {
                i.setDescription(db.getDescription());
            }
            if (db.getNumber() != null && !Objects.equals(db.getNumber(), i.getNumber())) {
                throw new IllegalStateException("Invoice.number is immutable");
            }
            if (db.getStage() != null && i.getStage() != null
                    && !Objects.equals(db.getStage().getId(), i.getStage().getId())) {
                throw new IllegalStateException("Invoice.stage is immutable");
            }
            if (db.getAmount() != null && i.getAmount() != null && db.getAmount().compareTo(i.getAmount()) != 0) {
                throw new IllegalStateException("Invoice.amount is immutable");
            }
            if (db.getVat() != null && i.getVat() != null && db.getVat().compareTo(i.getVat()) != 0) {
                throw new IllegalStateException("Invoice.vat is immutable");
            }
            if (!Objects.equals(db.getDescription(), i.getDescription())) {
                throw new IllegalStateException("Invoice.description is immutable");
            }

            if (db.getStatus() != null && i.getStatus() != null && db.getStatus() != i.getStatus()) {
                if (!isAllowedInvoiceStatusTransition(db.getStatus(), i.getStatus())) {
                    throw new IllegalStateException("Invoice.status transition is not allowed: " + db.getStatus() + " -> " + i.getStatus());
                }
                // Must be paid/confirmed before stage end
                if (i.getStage() != null && i.getStage().getDateTo() != null
                        && LocalDateTime.now().isAfter(i.getStage().getDateTo())) {
                    throw new IllegalStateException("Invoice must be paid before stage end date");
                }
                if (i.getStatus() == InvoiceStatus.PAID && i.getDate() == null) {
                    i.setDate(LocalDateTime.now());
                }
            }
        }

        if (i.getAmount() != null && i.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Invoice.amount must be positive");
        }

        if (calculationService.canCalculate(i.getAmount(), i.getVat())) {
            i.setTotalAmount(calculationService.calculateTotalAmount(i.getAmount(), i.getVat()));
        }
    }

    private Integer nextInvoiceNumberWithinContract(Invoice i) {
        if (i.getStage() == null || i.getStage().getContract() == null) {
            throw new IllegalStateException("Invoice.stage is required to generate number");
        }
        return dataManager.loadValue(
                        "select coalesce(max(inv.number), 0) + 1 from Invoice inv where inv.stage.contract.id = :contractId",
                        Integer.class)
                .parameter("contractId", i.getStage().getContract().getId())
                .one();
    }

    private boolean isAllowedInvoiceStatusTransition(InvoiceStatus from, InvoiceStatus to) {
        if (from == null || to == null) return false;
        if (from == to) return true;
        return switch (from) {
            case NOT_PAID -> to == InvoiceStatus.ON_APPROVAL;
            case ON_APPROVAL -> to == InvoiceStatus.PAID;
            case PAID -> false;
        };
    }

    @EventListener
    void onCertificateSaving(EntitySavingEvent<ServiceCompletionCertificate> event) {
        ServiceCompletionCertificate c = event.getEntity();

        if (event.isNewEntity() && c.getStatus() == null) {
            c.setStatus(statusService.getRequired("on_approval"));
        }

        if (c.getStage() != null) {
            if (event.isNewEntity()) {
                long invCount = dataManager.loadValue(
                                "select count(i) from Invoice i where i.stage.id = :sid",
                                Long.class)
                        .parameter("sid", c.getStage().getId())
                        .one();
                if (invCount < 1) {
                    throw new IllegalStateException("Cannot create certificate: stage must have at least one invoice");
                }
            }
            if (event.isNewEntity() && !allInvoicesPaid(c.getStage().getId())) {
                throw new IllegalStateException("Cannot create certificate: not all invoices are PAID for the stage");
            }
            if (c.getStage().getVat() != null) {
                c.setVat(c.getStage().getVat());
            }
            if (c.getStage().getAmount() != null) {
                c.setAmount(c.getStage().getAmount());
            }
            if (c.getStage().getTotalAmount() != null) {
                c.setTotalAmount(c.getStage().getTotalAmount());
            }
            if (c.getStage().getName() != null && (event.isNewEntity() || c.getDescription() == null)) {
                c.setDescription(calculationService.certificateDescription(c.getStage().getName()));
            }
        }

        if (event.isNewEntity()) {
            if (c.getNumber() == null) {
                c.setNumber(nextCertificateNumberWithinContract(c));
            }
        } else {
            ServiceCompletionCertificate db = dataManager.load(ServiceCompletionCertificate.class).id(c.getId()).one();
            // UI might send nulls for read-only fields; keep persisted values.
            if (c.getAmount() == null) {
                c.setAmount(db.getAmount());
            }
            if (c.getVat() == null) {
                c.setVat(db.getVat());
            }
            if (c.getTotalAmount() == null) {
                c.setTotalAmount(db.getTotalAmount());
            }
            if (c.getDescription() == null) {
                c.setDescription(db.getDescription());
            }

            if (db.getNumber() != null && !Objects.equals(db.getNumber(), c.getNumber())) {
                throw new IllegalStateException("Certificate.number is immutable");
            }
            if (db.getStage() != null && c.getStage() != null
                    && !Objects.equals(db.getStage().getId(), c.getStage().getId())) {
                throw new IllegalStateException("Certificate.stage is immutable");
            }
            if (db.getAmount() != null && c.getAmount() != null && db.getAmount().compareTo(c.getAmount()) != 0) {
                throw new IllegalStateException("Certificate.amount is immutable");
            }
            if (db.getVat() != null && c.getVat() != null && db.getVat().compareTo(c.getVat()) != 0) {
                throw new IllegalStateException("Certificate.vat is immutable");
            }
            if (db.getTotalAmount() != null && c.getTotalAmount() != null && db.getTotalAmount().compareTo(c.getTotalAmount()) != 0) {
                throw new IllegalStateException("Certificate.totalAmount is immutable");
            }
            if (!Objects.equals(db.getDescription(), c.getDescription())) {
                throw new IllegalStateException("Certificate.description is immutable");
            }

            // status transition: on_approval -> completed
            if (db.getStatus() != null && c.getStatus() != null
                    && !Objects.equals(db.getStatus().getId(), c.getStatus().getId())) {
                String from = db.getStatus().getCode();
                String to = c.getStatus().getCode();
                if (!("on_approval".equals(from) && "completed".equals(to))) {
                    throw new IllegalStateException("Certificate.status transition is not allowed: " + from + " -> " + to);
                }
                if (c.getStage() != null && !allInvoicesPaid(c.getStage().getId())) {
                    throw new IllegalStateException("Cannot complete certificate: not all invoices are PAID for the stage");
                }
                if (c.getDate() == null) {
                    c.setDate(LocalDateTime.now());
                }

                // After certificate completion: check stage overdue and update stage status
                if (c.getStage() != null) {
                    Stage stage = dataManager.load(Stage.class).id(c.getStage().getId()).one();
                    boolean overdue = stage.getDateTo() != null && LocalDateTime.now().isAfter(stage.getDateTo());
                    if (overdue) {
                        stage.setStatus(statusService.getRequired("exprired"));
                    } else if (stage.getStatus() != null && !"exprired".equals(stage.getStatus().getCode())) {
                        stage.setStatus(statusService.getRequired("completed"));
                    }
                    dataManager.save(stage);
                }
            }
        }

        if (calculationService.canCalculate(c.getAmount(), c.getVat())) {
            c.setTotalAmount(calculationService.calculateTotalAmount(c.getAmount(), c.getVat()));
        }
    }

    private boolean allInvoicesPaid(UUID stageId) {
        if (stageId == null) {
            return false;
        }
        List<InvoiceStatus> statuses = dataManager.loadValue(
                        "select i.status from Invoice i where i.stage.id = :stageId",
                        InvoiceStatus.class)
                .parameter("stageId", stageId)
                .list();
        return !statuses.isEmpty() && statuses.stream().allMatch(s -> s == InvoiceStatus.PAID);
    }

    private Integer nextCertificateNumberWithinContract(ServiceCompletionCertificate c) {
        if (c.getStage() == null || c.getStage().getContract() == null) {
            throw new IllegalStateException("Certificate.stage is required to generate number");
        }
        return dataManager.loadValue(
                        "select coalesce(max(cert.number), 0) + 1 from ServiceCompletionCertificate cert where cert.stage.contract.id = :contractId",
                        Integer.class)
                .parameter("contractId", c.getStage().getContract().getId())
                .one();
    }

    @EventListener
    void onCertificateChangedBeforeCommit(EntityChangedEvent<ServiceCompletionCertificate> event) {
        if (event.getType() == EntityChangedEvent.Type.DELETED) {
            return;
        }
        if (event.getChanges().isChanged("status")) {
            ServiceCompletionCertificate cert = dataManager.load(event.getEntityId()).one();
            if (cert.getStatus() != null && "completed".equals(cert.getStatus().getCode()) && cert.getDate() == null) {
                cert.setDate(LocalDateTime.now());
                dataManager.save(cert);
            }
        }
    }

    @EventListener
    void onContractChangedBeforeCommit(EntityChangedEvent<Contract> event) {
        if (event.getType() != EntityChangedEvent.Type.CREATED) {
            return;
        }
        Contract c = dataManager.load(event.getEntityId()).one();

        // default Stage only if none created manually yet
        if (c.getStages() == null || c.getStages().isEmpty()) {
            Stage s = dataManager.create(Stage.class);
            s.setContract(c);
            s.setName("Начало и конец");
            s.setDateFrom(c.getDateFrom());
            s.setDateTo(c.getDateTo());
            s.setAmount(c.getAmount());
            s.setVat(c.getVat());
            if (calculationService.canCalculate(s.getAmount(), s.getVat())) {
                s.setTotalAmount(calculationService.calculateTotalAmount(s.getAmount(), s.getVat()));
            }
            s.setStatus(statusService.getRequired("new"));
            dataManager.save(s);
        }
    }

    @EventListener
    void onStageChangedBeforeCommit(EntityChangedEvent<Stage> event) {
        if (event.getType() == EntityChangedEvent.Type.DELETED) {
            return;
        }
        Stage stage = dataManager.load(event.getEntityId()).one();
        if (stage.getContract() == null) {
            return;
        }
        Contract contract = dataManager.load(Contract.class).id(stage.getContract().getId()).one();

        BigDecimal sum = dataManager.loadValue(
                        "select coalesce(sum(s.amount), 0) from Stage s where s.contract.id = :contractId",
                        BigDecimal.class)
                .parameter("contractId", contract.getId())
                .one()
                .setScale(2, RoundingMode.HALF_UP);

        contract.setAmount(sum);
        if (calculationService.canCalculate(contract.getAmount(), contract.getVat())) {
            contract.setTotalAmount(calculationService.calculateTotalAmount(contract.getAmount(), contract.getVat()));
        }
        dataManager.save(contract);
    }

    private Organization getRogaIKopyta() {
        return dataManager.load(Organization.class)
                .query("select o from Organization o where o.name = :name")
                .parameter("name", "Рога и копыта")
                .optional()
                .orElse(null);
    }

    private User pickOtherUser(User notThis) {
        List<User> users = dataManager.load(User.class)
                .query("select u from ectt_User u where u.username <> :username")
                .parameter("username", notThis.getUsername())
                .list();
        if (users.isEmpty()) {
            throw new IllegalStateException("At least 2 users are required to set performerResponsible");
        }
        return users.get(new Random().nextInt(users.size()));
    }

    private boolean isAllowedContractStatusTransition(String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        if (Objects.equals(from, to)) {
            return true;
        }
        if ("exprired".equals(to)) {
            return !"exprired".equals(from) && !"completed".equals(from) && !"canceled".equals(from);
        }
        return switch (from) {
            case "new" -> "on_approval".equals(to) || "canceled".equals(to);
            case "on_approval" -> "active".equals(to) || "new".equals(to);
            case "active" -> "completed".equals(to) || "exprired".equals(to);
            default -> false;
        };
    }

    @EventListener
    void onAttachmentSaving(EntitySavingEvent<Attachment> event) {
        Attachment a = event.getEntity();
        int owners =
                (a.getContract() != null ? 1 : 0)
                        + (a.getInvoice() != null ? 1 : 0)
                        + (a.getCertificate() != null ? 1 : 0);
        if (owners != 1) {
            throw new IllegalStateException("Attachment must have exactly one owner: Contract OR Invoice OR Certificate");
        }
    }
}

