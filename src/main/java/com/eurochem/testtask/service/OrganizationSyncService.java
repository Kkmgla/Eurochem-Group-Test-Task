package com.eurochem.testtask.service;

import com.eurochem.testtask.entity.Organization;
import com.fasterxml.jackson.databind.JsonNode;
import io.jmix.core.DataManager;
import io.jmix.core.Metadata;
import io.jmix.core.querycondition.PropertyCondition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
public class OrganizationSyncService {

    private static final Logger log = LoggerFactory.getLogger(OrganizationSyncService.class);

    private final CounterpartiesClient client;
    private final DataManager dataManager;
    private final Metadata metadata;
    private final boolean counterpartiesEnabled;

    public OrganizationSyncService(CounterpartiesClient client,
                                   DataManager dataManager,
                                   Metadata metadata,
                                   @Value("${app.counterparties.enabled:false}") boolean counterpartiesEnabled) {
        this.client = client;
        this.dataManager = dataManager;
        this.metadata = metadata;
        this.counterpartiesEnabled = counterpartiesEnabled;
    }

    public SyncResult sync() {
        if (!counterpartiesEnabled) {
            return SyncResult.disabled();
        }

        final List<JsonNode> items;
        try {
            items = client.fetchCounterparties();
        } catch (RestClientException e) {
            log.warn("Counterparties stub request failed: {}", e.getMessage());
            return SyncResult.error(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
        } catch (IllegalStateException e) {
            log.warn("Counterparties sync failed: {}", e.getMessage());
            return SyncResult.error(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
        }

        int created = 0;
        int updated = 0;

        for (JsonNode item : items) {
            String name = text(item, "name", "fullName", "title");
            String taxNumber = text(item, "taxNumber", "inn", "tin");
            String registrationNumber = text(item, "registrationNumber", "ogrn", "regNumber");
            Boolean escapeVat = bool(item, "escapeVat", "escape_vat", "vatExempt");

            if (isBlank(name) || isBlank(taxNumber) || isBlank(registrationNumber)) {
                continue;
            }

            Organization org = dataManager.load(Organization.class)
                    .condition(PropertyCondition.equal("taxNumber", taxNumber))
                    .optional()
                    .orElseGet(() -> {
                        Organization o = metadata.create(Organization.class);
                        o.setTaxNumber(taxNumber);
                        return o;
                    });

            boolean isNew = org.getId() == null;

            boolean changed = false;
            if (!Objects.equals(org.getName(), name)) {
                org.setName(name);
                changed = true;
            }
            if (!Objects.equals(org.getRegistrationNumber(), registrationNumber)) {
                org.setRegistrationNumber(registrationNumber);
                changed = true;
            }
            if (escapeVat != null && !Objects.equals(org.getEscapeVat(), escapeVat)) {
                org.setEscapeVat(escapeVat);
                changed = true;
            } else if (org.getEscapeVat() == null) {
                org.setEscapeVat(false);
                changed = true;
            }

            if (isNew) {
                dataManager.save(org);
                created++;
            } else if (changed) {
                dataManager.save(org);
                updated++;
            }
        }

        return SyncResult.success(created, updated);
    }

    private static String text(JsonNode node, String... keys) {
        for (String k : keys) {
            JsonNode v = node.get(k);
            if (v != null && v.isTextual()) {
                String s = v.asText();
                if (!isBlank(s)) return s;
            }
        }
        return null;
    }

    private static Boolean bool(JsonNode node, String... keys) {
        for (String k : keys) {
            JsonNode v = node.get(k);
            if (v == null || v.isNull()) continue;
            if (v.isBoolean()) return v.asBoolean();
            if (v.isTextual()) {
                String s = v.asText().trim().toLowerCase(Locale.ROOT);
                if ("true".equals(s) || "1".equals(s) || "yes".equals(s)) return true;
                if ("false".equals(s) || "0".equals(s) || "no".equals(s)) return false;
            }
            if (v.isInt() || v.isLong()) {
                return v.asInt() != 0;
            }
        }
        return null;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    public record SyncResult(int created, int updated, Kind kind, String errorDetail) {

        public enum Kind {
            SUCCESS,
            DISABLED,
            ERROR
        }

        static SyncResult success(int created, int updated) {
            return new SyncResult(created, updated, Kind.SUCCESS, null);
        }

        static SyncResult disabled() {
            return new SyncResult(0, 0, Kind.DISABLED, null);
        }

        static SyncResult error(String detail) {
            return new SyncResult(0, 0, Kind.ERROR, detail);
        }
    }
}

