package com.eurochem.testtask.service;

import com.eurochem.testtask.entity.Contract;
import com.eurochem.testtask.entity.Stage;
import io.jmix.core.DataManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class OverdueService {

    private final DataManager dataManager;
    private final StatusService statusService;
    private final ContractWorkflowService contractWorkflowService;

    public OverdueService(DataManager dataManager,
                          StatusService statusService,
                          ContractWorkflowService contractWorkflowService) {
        this.dataManager = dataManager;
        this.statusService = statusService;
        this.contractWorkflowService = contractWorkflowService;
    }

    @Transactional
    public void checkAndApplyContractOverdue(UUID contractId) {
        Optional<Contract> contractOpt = dataManager.load(Contract.class).id(contractId).optional();
        if (contractOpt.isEmpty()) {
            return;
        }
        Contract contract = contractOpt.get();
        String code = contract.getStatus() != null ? contract.getStatus().getCode() : null;
        if ("exprired".equals(code) || "completed".equals(code) || "canceled".equals(code)) {
            return;
        }
        if (contract.getDateTo() == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(contract.getDateTo())) {
            return;
        }

        contractWorkflowService.cancelOpenTasksForContractTree(contract.getId());
        contract.setStatus(statusService.getRequired("exprired"));
        dataManager.save(contract);

        List<Stage> stages = dataManager.load(Stage.class)
                .query("select s from Stage s where s.contract.id = :cid")
                .parameter("cid", contract.getId())
                .list();
        for (Stage s : stages) {
            String sc = s.getStatus() != null ? s.getStatus().getCode() : null;
            if ("active".equals(sc)) {
                s.setStatus(statusService.getRequired("canceled"));
                dataManager.save(s);
            }
        }
    }

    @Transactional
    public void checkAndApplyStageOverdue(UUID stageId) {
        Optional<Stage> stageOpt = dataManager.load(Stage.class).id(stageId).optional();
        if (stageOpt.isEmpty()) {
            return;
        }
        Stage stage = stageOpt.get();
        if (stage.getContract() == null) {
            return;
        }
        String sc = stage.getStatus() != null ? stage.getStatus().getCode() : null;
        if ("exprired".equals(sc) || "completed".equals(sc) || "canceled".equals(sc)) {
            return;
        }
        if (stage.getDateTo() == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(stage.getDateTo())) {
            return;
        }

        UUID contractId = stage.getContract().getId();
        contractWorkflowService.cancelOpenTasksForContractTree(contractId);

        stage.setStatus(statusService.getRequired("exprired"));
        dataManager.save(stage);

        List<Stage> siblings = dataManager.load(Stage.class)
                .query("select s from Stage s where s.contract.id = :cid and s.id <> :sid")
                .parameter("cid", contractId)
                .parameter("sid", stage.getId())
                .list();
        for (Stage s : siblings) {
            String c = s.getStatus() != null ? s.getStatus().getCode() : null;
            if ("active".equals(c)) {
                s.setStatus(statusService.getRequired("canceled"));
                dataManager.save(s);
            }
        }

        Contract contract = dataManager.load(Contract.class).id(contractId).one();
        contract.setStatus(statusService.getRequired("exprired"));
        dataManager.save(contract);
    }

    public boolean isContractOverdueByDate(Contract contract) {
        if (contract == null || contract.getDateTo() == null) {
            return false;
        }
        return !LocalDateTime.now().isBefore(contract.getDateTo());
    }
}
