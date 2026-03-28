package com.eurochem.testtask.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.UUID;

@Service
public class ContractStatusNotificationService {

    private final AsyncContractMailService asyncContractMailService;

    public ContractStatusNotificationService(AsyncContractMailService asyncContractMailService) {
        this.asyncContractMailService = asyncContractMailService;
    }

    public void scheduleNotifyAfterCommit(UUID contractId, String previousStatusCode, String newStatusCode) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            asyncContractMailService.sendContractStatusChange(contractId, previousStatusCode, newStatusCode);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                asyncContractMailService.sendContractStatusChange(contractId, previousStatusCode, newStatusCode);
            }
        });
    }
}
