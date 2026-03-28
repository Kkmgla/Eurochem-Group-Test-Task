package com.eurochem.testtask.service;

import com.eurochem.testtask.entity.Contract;
import com.eurochem.testtask.entity.Invoice;
import com.eurochem.testtask.entity.InvoiceStatus;
import com.eurochem.testtask.entity.ProcessTask;
import com.eurochem.testtask.entity.ProcessTaskState;
import com.eurochem.testtask.entity.User;
import com.eurochem.testtask.process.InvoiceProcessAction;
import com.eurochem.testtask.process.InvoiceProcessStep;
import io.jmix.core.DataManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class InvoiceWorkflowService {

    public static final String ENTITY_INVOICE = "Invoice";

    private final DataManager dataManager;

    public InvoiceWorkflowService(DataManager dataManager) {
        this.dataManager = dataManager;
    }

    @Transactional
    public void scheduleDeclarePaymentTaskIfNeeded(UUID invoiceId) {
        Invoice inv = dataManager.load(Invoice.class).id(invoiceId).one();
        if (inv.getStatus() != InvoiceStatus.NOT_PAID) {
            return;
        }
        if (findOpenInvoiceTask(invoiceId).isPresent()) {
            return;
        }
        Contract contract = inv.getStage() != null && inv.getStage().getContract() != null
                ? dataManager.load(Contract.class).id(inv.getStage().getContract().getId()).one()
                : null;
        if (contract == null || contract.getCustomerResponsible() == null) {
            return;
        }
        createOpenTask(ENTITY_INVOICE, invoiceId, contract.getCustomerResponsible(),
                InvoiceProcessStep.CUSTOMER_DECLARE, "Invoice: declare payment");
    }

    @Transactional
    public void applyTransition(UUID invoiceId, String action, User actor) {
        Invoice inv = dataManager.load(Invoice.class).id(invoiceId).one();
        ProcessTask task = findOpenInvoiceTask(invoiceId)
                .orElseThrow(() -> new IllegalStateException("No open task for this invoice"));
        if (task.getAssignee() == null || !Objects.equals(task.getAssignee().getId(), actor.getId())) {
            throw new IllegalStateException("Not assignee of invoice task");
        }
        String step = task.getStepCode();
        Contract contract = dataManager.load(Contract.class).id(inv.getStage().getContract().getId()).one();

        if (InvoiceProcessStep.CUSTOMER_DECLARE.equals(step)
                && InvoiceProcessAction.DECLARE_PAYMENT.equals(action)) {
            if (inv.getStatus() != InvoiceStatus.NOT_PAID) {
                throw new IllegalStateException("Invoice must be NOT_PAID");
            }
            completeTask(task, action);
            inv.setStatus(InvoiceStatus.ON_APPROVAL);
            dataManager.save(inv);
            if (contract.getPerformerResponsible() == null) {
                throw new IllegalStateException("Contract has no performer responsible");
            }
            createOpenTask(ENTITY_INVOICE, invoiceId, contract.getPerformerResponsible(),
                    InvoiceProcessStep.PERFORMER_CONFIRM, "Invoice: confirm payment received");
        } else if (InvoiceProcessStep.PERFORMER_CONFIRM.equals(step)
                && InvoiceProcessAction.CONFIRM_PAYMENT.equals(action)) {
            if (inv.getStatus() != InvoiceStatus.ON_APPROVAL) {
                throw new IllegalStateException("Invoice must be ON_APPROVAL");
            }
            completeTask(task, action);
            inv.setStatus(InvoiceStatus.PAID);
            inv.setDate(LocalDateTime.now());
            dataManager.save(inv);
        } else {
            throw new IllegalStateException("Unknown invoice workflow action for step " + step + ": " + action);
        }
    }

    public Optional<ProcessTask> findOpenInvoiceTask(UUID invoiceId) {
        return dataManager.load(ProcessTask.class)
                .query("select t from ProcessTask t where t.entityType = :et and t.entityId = :eid and t.state = :st")
                .parameter("et", ENTITY_INVOICE)
                .parameter("eid", invoiceId)
                .parameter("st", ProcessTaskState.OPEN.getId())
                .optional();
    }

    private void createOpenTask(String entityType, UUID entityId, User assignee, String step, String title) {
        ProcessTask t = dataManager.create(ProcessTask.class);
        t.setEntityType(entityType);
        t.setEntityId(entityId);
        t.setTransitionCode("OPEN");
        t.setInitiator("workflow");
        t.setCreatedAt(LocalDateTime.now());
        t.setTitle(title);
        t.setAssignee(assignee);
        t.setState(ProcessTaskState.OPEN.getId());
        t.setStepCode(step);
        dataManager.save(t);
    }

    private void completeTask(ProcessTask task, String transitionCode) {
        task.setState(ProcessTaskState.DONE.getId());
        task.setCompletedAt(LocalDateTime.now());
        task.setTransitionCode(transitionCode);
        dataManager.save(task);
    }
}
