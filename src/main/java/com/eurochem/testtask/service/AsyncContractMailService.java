package com.eurochem.testtask.service;

import com.eurochem.testtask.entity.Contract;
import com.eurochem.testtask.entity.User;
import io.jmix.core.DataManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

@Service
public class AsyncContractMailService {

    private static final Logger log = LoggerFactory.getLogger(AsyncContractMailService.class);

    private final DataManager dataManager;

    @Autowired(required = false)
    private JavaMailSender javaMailSender;

    public AsyncContractMailService(DataManager dataManager) {
        this.dataManager = dataManager;
    }

    @Async
    public void sendContractStatusChange(UUID contractId, String previousStatusCode, String newStatusCode) {
        try {
            Contract c = dataManager.load(Contract.class).id(contractId).one();
            Set<String> recipients = new LinkedHashSet<>();
            addEmail(recipients, c.getCustomerResponsible());
            addEmail(recipients, c.getPerformerResponsible());
            if (recipients.isEmpty()) {
                log.info("Contract status {} -> {}: no recipient emails", previousStatusCode, newStatusCode);
                return;
            }
            String subject = "Contract " + (c.getNumber() != null ? c.getNumber() : c.getId())
                    + " status: " + previousStatusCode + " -> " + newStatusCode;
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(recipients.toArray(String[]::new));
            msg.setSubject(subject);
            msg.setText(subject);

            if (javaMailSender != null) {
                try {
                    javaMailSender.send(msg);
                } catch (Exception mailEx) {
                    log.warn("Mail send failed (check spring.mail): {}", mailEx.getMessage());
                }
            } else {
                log.info("No JavaMailSender — would send to {}: {}", recipients, subject);
            }
        } catch (Exception e) {
            log.warn("Contract async notification failed: {}", e.getMessage());
        }
    }

    private static void addEmail(Set<String> to, User u) {
        if (u == null || u.getEmail() == null || u.getEmail().isBlank()) {
            return;
        }
        to.add(u.getEmail().trim());
    }
}
