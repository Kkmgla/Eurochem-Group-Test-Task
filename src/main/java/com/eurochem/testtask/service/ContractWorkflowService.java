package com.eurochem.testtask.service;

import com.eurochem.testtask.entity.Contract;
import com.eurochem.testtask.entity.ProcessTask;
import com.eurochem.testtask.entity.ProcessTaskState;
import com.eurochem.testtask.entity.Stage;
import com.eurochem.testtask.entity.Status;
import com.eurochem.testtask.entity.User;
import com.eurochem.testtask.process.ContractProcessAction;
import com.eurochem.testtask.process.ContractProcessStep;
import io.jmix.core.DataManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class ContractWorkflowService {

    public static final String ENTITY_CONTRACT = "Contract";

    private final DataManager dataManager;
    private final StatusService statusService;
    private final ContractStatusNotificationService contractStatusNotificationService;

    public ContractWorkflowService(DataManager dataManager,
                                   StatusService statusService,
                                   ContractStatusNotificationService contractStatusNotificationService) {
        this.dataManager = dataManager;
        this.statusService = statusService;
        this.contractStatusNotificationService = contractStatusNotificationService;
    }

    @Transactional
    public void scheduleInitialPerformerTask(UUID contractId) {
        Contract c = dataManager.load(Contract.class).id(contractId).one();
        if (!"new".equals(code(c.getStatus()))) {
            return;
        }
        if (findOpenContractTask(contractId).isPresent()) {
            return;
        }
        if (c.getPerformerResponsible() == null) {
            return;
        }
        createOpenTask(c.getId(), c.getPerformerResponsible(), ContractProcessStep.PERFORMER_INITIAL,
                "Contract: submit for approval or cancel");
    }

    @Transactional
    public void applyTransition(UUID contractId, String action, User actor) {
        Contract contract = dataManager.load(Contract.class).id(contractId).one();
        String prevStatus = code(contract.getStatus());

        ProcessTask task = findOpenContractTask(contractId)
                .orElseThrow(() -> new IllegalStateException("No open workflow task for this contract"));
        if (task.getAssignee() == null || !Objects.equals(task.getAssignee().getId(), actor.getId())) {
            throw new IllegalStateException("Current user is not the assignee of the open task");
        }

        String step = task.getStepCode();
        String nextStatusCode = null;

        if (ContractProcessStep.PERFORMER_INITIAL.equals(step)) {
            if (ContractProcessAction.SEND_TO_APPROVAL.equals(action)) {
                if (!"new".equals(prevStatus)) {
                    throw new IllegalStateException("Invalid state for send to approval");
                }
                nextStatusCode = "on_approval";
                completeTask(task, action);
                contract.setStatus(statusService.getRequired(nextStatusCode));
                dataManager.save(contract);
                createOpenTask(contractId, contract.getCustomerResponsible(), ContractProcessStep.CUSTOMER_REVIEW,
                        "Contract: approve or send for rework");
            } else if (ContractProcessAction.CANCEL_NEW.equals(action)) {
                if (!"new".equals(prevStatus)) {
                    throw new IllegalStateException("Cancel is only allowed from NEW");
                }
                nextStatusCode = "canceled";
                completeTask(task, action);
                contract.setStatus(statusService.getRequired(nextStatusCode));
                dataManager.save(contract);
            } else {
                throw new IllegalStateException("Unknown action for performer initial: " + action);
            }
        } else if (ContractProcessStep.CUSTOMER_REVIEW.equals(step)) {
            if (ContractProcessAction.CUSTOMER_APPROVE.equals(action)) {
                if (!"on_approval".equals(prevStatus)) {
                    throw new IllegalStateException("Invalid state for customer approve");
                }
                if (contract.getDateTo() != null && !LocalDateTime.now().isBefore(contract.getDateTo())) {
                    throw new IllegalStateException("Cannot activate contract: end date reached (overdue)");
                }
                nextStatusCode = "active";
                completeTask(task, action);
                contract.setSignedDate(LocalDateTime.now());
                contract.setStatus(statusService.getRequired(nextStatusCode));
                dataManager.save(contract);
            } else if (ContractProcessAction.CUSTOMER_REWORK.equals(action)) {
                if (!"on_approval".equals(prevStatus)) {
                    throw new IllegalStateException("Invalid state for rework");
                }
                nextStatusCode = "new";
                completeTask(task, action);
                contract.setStatus(statusService.getRequired(nextStatusCode));
                dataManager.save(contract);
                createOpenTask(contractId, contract.getPerformerResponsible(), ContractProcessStep.PERFORMER_INITIAL,
                        "Contract: submit for approval or cancel");
            } else {
                throw new IllegalStateException("Unknown action for customer review: " + action);
            }
        } else if (ContractProcessStep.PERFORMER_CLOSE.equals(step)) {
            if (ContractProcessAction.COMPLETE_CONTRACT.equals(action)) {
                if (!"active".equals(prevStatus)) {
                    throw new IllegalStateException("Invalid state for contract completion");
                }
                nextStatusCode = "completed";
                completeTask(task, action);
                contract.setStatus(statusService.getRequired(nextStatusCode));
                dataManager.save(contract);
            } else {
                throw new IllegalStateException("Unknown action for performer close: " + action);
            }
        } else {
            throw new IllegalStateException("Unknown workflow step: " + step);
        }

        if (nextStatusCode != null) {
            contractStatusNotificationService.scheduleNotifyAfterCommit(contractId, prevStatus, nextStatusCode);
        }
    }

    @Transactional
    public void afterStageCompleted(UUID stageId) {
        Stage stage = dataManager.load(Stage.class).id(stageId).one();
        if (stage.getContract() == null) {
            return;
        }
        UUID contractId = stage.getContract().getId();
        Contract contract = dataManager.load(Contract.class).id(contractId).one();
        if (!"active".equals(code(contract.getStatus()))) {
            return;
        }
        List<Stage> stages = dataManager.load(Stage.class)
                .query("select s from Stage s where s.contract.id = :cid")
                .parameter("cid", contractId)
                .list();
        boolean allCompleted = !stages.isEmpty()
                && stages.stream().allMatch(s -> "completed".equals(code(s.getStatus())));
        if (!allCompleted) {
            return;
        }
        if (findOpenContractTask(contractId).isPresent()) {
            return;
        }
        if (contract.getPerformerResponsible() == null) {
            return;
        }
        createOpenTask(contractId, contract.getPerformerResponsible(), ContractProcessStep.PERFORMER_CLOSE,
                "Contract: all stages completed — close contract");
    }

    public Optional<ProcessTask> findOpenContractTask(UUID contractId) {
        return dataManager.load(ProcessTask.class)
                .query("select t from ProcessTask t where t.entityType = :et and t.entityId = :eid and t.state = :st")
                .parameter("et", ENTITY_CONTRACT)
                .parameter("eid", contractId)
                .parameter("st", ProcessTaskState.OPEN.getId())
                .optional();
    }

    public Optional<ProcessTask> findOpenTaskForEntity(String entityType, UUID entityId) {
        return dataManager.load(ProcessTask.class)
                .query("select t from ProcessTask t where t.entityType = :et and t.entityId = :eid and t.state = :st")
                .parameter("et", entityType)
                .parameter("eid", entityId)
                .parameter("st", ProcessTaskState.OPEN.getId())
                .optional();
    }

    @Transactional
    public void cancelOpenTasksForContractTree(UUID contractId) {
        List<ProcessTask> tasks = dataManager.load(ProcessTask.class)
                .query("select t from ProcessTask t where t.state = :st and ("
                        + "(t.entityType = :cet and t.entityId = :cid) or "
                        + "(t.entityType = 'Stage' and t.entityId in (select s.id from Stage s where s.contract.id = :cid)) or "
                        + "(t.entityType = 'Invoice' and t.entityId in (select i.id from Invoice i where i.stage.contract.id = :cid)) or "
                        + "(t.entityType = 'ServiceCompletionCertificate' and t.entityId in "
                        + "(select c.id from ServiceCompletionCertificate c where c.stage.contract.id = :cid))"
                        + ")")
                .parameter("st", ProcessTaskState.OPEN.getId())
                .parameter("cet", ENTITY_CONTRACT)
                .parameter("cid", contractId)
                .list();
        for (ProcessTask t : tasks) {
            t.setState(ProcessTaskState.CANCELLED.getId());
            t.setCompletedAt(LocalDateTime.now());
            t.setTransitionCode("CANCELLED_OVERDUE");
            dataManager.save(t);
        }
    }

    private void createOpenTask(UUID contractId, User assignee, String stepCode, String title) {
        if (assignee == null) {
            throw new IllegalStateException("Assignee is required for workflow task");
        }
        ProcessTask t = dataManager.create(ProcessTask.class);
        t.setEntityType(ENTITY_CONTRACT);
        t.setEntityId(contractId);
        t.setTransitionCode("OPEN");
        t.setInitiator("workflow");
        t.setCreatedAt(LocalDateTime.now());
        t.setTitle(title);
        t.setAssignee(assignee);
        t.setState(ProcessTaskState.OPEN.getId());
        t.setStepCode(stepCode);
        dataManager.save(t);
    }

    private void completeTask(ProcessTask task, String transitionCode) {
        task.setState(ProcessTaskState.DONE.getId());
        task.setCompletedAt(LocalDateTime.now());
        task.setTransitionCode(transitionCode);
        dataManager.save(task);
    }

    private static String code(Status s) {
        return s != null ? s.getCode() : null;
    }
}
