package com.eurochem.testtask.service;

import com.eurochem.testtask.entity.ProcessTask;
import com.eurochem.testtask.entity.ProcessTaskState;
import com.eurochem.testtask.entity.User;
import io.jmix.core.DataManager;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class ProcessTaskService {

    private final DataManager dataManager;
    private final CurrentApplicationUserService currentApplicationUserService;

    public ProcessTaskService(DataManager dataManager, CurrentApplicationUserService currentApplicationUserService) {
        this.dataManager = dataManager;
        this.currentApplicationUserService = currentApplicationUserService;
    }

    public void completeTask(String entityType, UUID entityId, String transitionCode, String title) {
        ProcessTask task = dataManager.create(ProcessTask.class);
        task.setEntityType(entityType);
        task.setEntityId(entityId);
        task.setTransitionCode(transitionCode);
        task.setTitle(title);
        task.setCreatedAt(LocalDateTime.now());
        task.setCompletedAt(LocalDateTime.now());
        task.setState(ProcessTaskState.DONE.getId());
        task.setInitiator(resolveUsername());
        currentApplicationUserService.currentUser().ifPresent(task::setAssignee);
        dataManager.save(task);
    }

    private String resolveUsername() {
        return currentApplicationUserService.currentUser()
                .map(User::getUsername)
                .orElse("system");
    }
}
