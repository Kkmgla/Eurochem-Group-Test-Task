package com.eurochem.testtask.listener;

import com.eurochem.testtask.entity.Organization;
import com.eurochem.testtask.entity.Status;
import io.jmix.core.DataManager;
import io.jmix.core.event.EntityChangedEvent;
import io.jmix.core.event.EntitySavingEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class DeletionConstraintsListener {

    private final DataManager dataManager;

    public DeletionConstraintsListener(DataManager dataManager) {
        this.dataManager = dataManager;
    }

    @EventListener
    public void onStatusChangedBeforeCommit(EntityChangedEvent<Status> event) {
        if (event.getType() != EntityChangedEvent.Type.DELETED) {
            return;
        }
        throw new IllegalStateException("Status cannot be deleted");
    }

    @EventListener
    public void onStatusSaving(EntitySavingEvent<Status> event) {
        Status status = event.getEntity();
        if (event.isNewEntity()) {
            throw new IllegalStateException("Status cannot be created");
        }
        Status db = dataManager.load(Status.class).id(status.getId()).one();
        if (!db.getCode().equals(status.getCode())) {
            throw new IllegalStateException("Only Status.name can be edited");
        }
    }

    @EventListener
    public void onOrganizationChangedBeforeCommit(EntityChangedEvent<Organization> event) {
        if (event.getType() != EntityChangedEvent.Type.DELETED) {
            return;
        }
        var orgId = event.getEntityId().getValue();
        Organization org = dataManager.load(Organization.class).id(orgId).one();
        if ("Рога и копыта".equals(org.getName())) {
            throw new IllegalStateException("Organization 'Рога и копыта' cannot be deleted");
        }

        long used = dataManager.loadValue(
                        "select count(c) from Contract c where c.customer.id = :orgId or c.performer.id = :orgId",
                        Long.class)
                .parameter("orgId", orgId)
                .one();
        if (used > 0) {
            throw new IllegalStateException("Organization cannot be deleted because it is used in contracts");
        }
    }
}

