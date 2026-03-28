package com.eurochem.testtask.service;

import com.eurochem.testtask.entity.Status;
import io.jmix.core.DataManager;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class StatusService {

    private final DataManager dataManager;
    private final Map<String, Status> cache = new ConcurrentHashMap<>();

    public StatusService(DataManager dataManager) {
        this.dataManager = dataManager;
    }

    public Status getRequired(String code) {
        return cache.computeIfAbsent(code, c ->
                dataManager.load(Status.class)
                        .query("select s from Status s where s.code = :code")
                        .parameter("code", c)
                        .one()
        );
    }
}

