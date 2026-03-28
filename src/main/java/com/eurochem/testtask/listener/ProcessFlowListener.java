package com.eurochem.testtask.listener;

import com.eurochem.testtask.entity.Contract;
import com.eurochem.testtask.entity.Invoice;
import com.eurochem.testtask.entity.ServiceCompletionCertificate;
import com.eurochem.testtask.entity.Stage;
import com.eurochem.testtask.service.CertificateWorkflowService;
import com.eurochem.testtask.service.ContractWorkflowService;
import com.eurochem.testtask.service.InvoiceWorkflowService;
import io.jmix.core.DataManager;
import io.jmix.core.event.EntityChangedEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class ProcessFlowListener {

    private final DataManager dataManager;
    private final ContractWorkflowService contractWorkflowService;
    private final InvoiceWorkflowService invoiceWorkflowService;
    private final CertificateWorkflowService certificateWorkflowService;

    public ProcessFlowListener(DataManager dataManager,
                               ContractWorkflowService contractWorkflowService,
                               InvoiceWorkflowService invoiceWorkflowService,
                               CertificateWorkflowService certificateWorkflowService) {
        this.dataManager = dataManager;
        this.contractWorkflowService = contractWorkflowService;
        this.invoiceWorkflowService = invoiceWorkflowService;
        this.certificateWorkflowService = certificateWorkflowService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onContractCreated(EntityChangedEvent<Contract> event) {
        if (event.getType() != EntityChangedEvent.Type.CREATED) {
            return;
        }
        Contract c = dataManager.load(event.getEntityId()).one();
        contractWorkflowService.scheduleInitialPerformerTask(c.getId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onStageStatusChanged(EntityChangedEvent<Stage> event) {
        if (event.getType() == EntityChangedEvent.Type.DELETED) {
            return;
        }
        if (!event.getChanges().isChanged("status")) {
            return;
        }
        Stage s = dataManager.load(event.getEntityId()).one();
        if (s.getStatus() != null && "completed".equals(s.getStatus().getCode())) {
            contractWorkflowService.afterStageCompleted(s.getId());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInvoiceCreated(EntityChangedEvent<Invoice> event) {
        if (event.getType() != EntityChangedEvent.Type.CREATED) {
            return;
        }
        Invoice i = dataManager.load(event.getEntityId()).one();
        invoiceWorkflowService.scheduleDeclarePaymentTaskIfNeeded(i.getId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCertificateCreated(EntityChangedEvent<ServiceCompletionCertificate> event) {
        if (event.getType() != EntityChangedEvent.Type.CREATED) {
            return;
        }
        ServiceCompletionCertificate c = dataManager.load(event.getEntityId()).one();
        certificateWorkflowService.scheduleCustomerConfirmTaskIfNeeded(c.getId());
    }
}
