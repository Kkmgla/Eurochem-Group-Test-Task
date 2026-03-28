package com.eurochem.testtask.service;

import com.eurochem.testtask.entity.Contract;
import com.eurochem.testtask.entity.ProcessTask;
import com.eurochem.testtask.entity.ProcessTaskState;
import com.eurochem.testtask.entity.ServiceCompletionCertificate;
import com.eurochem.testtask.entity.Status;
import com.eurochem.testtask.entity.User;
import com.eurochem.testtask.process.CertificateProcessStep;
import io.jmix.core.DataManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class CertificateWorkflowService {

    public static final String ENTITY_CERTIFICATE = "ServiceCompletionCertificate";

    private final DataManager dataManager;
    private final StatusService statusService;

    public CertificateWorkflowService(DataManager dataManager, StatusService statusService) {
        this.dataManager = dataManager;
        this.statusService = statusService;
    }

    @Transactional
    public void scheduleCustomerConfirmTaskIfNeeded(UUID certificateId) {
        ServiceCompletionCertificate cert = dataManager.load(ServiceCompletionCertificate.class).id(certificateId).one();
        if (findOpenCertTask(certificateId).isPresent()) {
            return;
        }
        Contract contract = dataManager.load(Contract.class).id(cert.getStage().getContract().getId()).one();
        if (contract.getCustomerResponsible() == null) {
            return;
        }
        createOpenTask(certificateId, contract.getCustomerResponsible(),
                CertificateProcessStep.CUSTOMER_CONFIRM_RECEIPT, "Certificate: confirm receipt");
    }

    @Transactional
    public void confirmReceipt(UUID certificateId, User actor) {
        ServiceCompletionCertificate cert = dataManager.load(ServiceCompletionCertificate.class).id(certificateId).one();
        ProcessTask task = findOpenCertTask(certificateId)
                .orElseThrow(() -> new IllegalStateException("No open task for this certificate"));
        if (task.getAssignee() == null || !Objects.equals(task.getAssignee().getId(), actor.getId())) {
            throw new IllegalStateException("Only assignee can confirm certificate receipt");
        }
        if (!CertificateProcessStep.CUSTOMER_CONFIRM_RECEIPT.equals(task.getStepCode())) {
            throw new IllegalStateException("Invalid certificate workflow step");
        }
        Contract contract = dataManager.load(Contract.class).id(cert.getStage().getContract().getId()).one();
        User cr = contract.getCustomerResponsible();
        if (cr == null || !Objects.equals(cr.getId(), actor.getId())) {
            throw new IllegalStateException("Customer responsible must confirm");
        }

        completeTask(task, "CONFIRM_RECEIPT");
        cert.setStatus(statusService.getRequired("completed"));
        if (cert.getDate() == null) {
            cert.setDate(LocalDateTime.now());
        }
        dataManager.save(cert);
    }

    public Optional<ProcessTask> findOpenCertTask(UUID certificateId) {
        return dataManager.load(ProcessTask.class)
                .query("select t from ProcessTask t where t.entityType = :et and t.entityId = :eid and t.state = :st")
                .parameter("et", ENTITY_CERTIFICATE)
                .parameter("eid", certificateId)
                .parameter("st", ProcessTaskState.OPEN.getId())
                .optional();
    }

    private void createOpenTask(UUID certificateId, User assignee, String step, String title) {
        ProcessTask t = dataManager.create(ProcessTask.class);
        t.setEntityType(ENTITY_CERTIFICATE);
        t.setEntityId(certificateId);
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
