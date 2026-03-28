package com.eurochem.testtask.entity;

import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.JmixEntity;
import io.jmix.core.metamodel.annotation.DependsOnProperties;
import io.jmix.core.metamodel.annotation.InstanceName;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.util.UUID;

@JmixEntity
@Entity
@Table(name = "ORGANIZATION", uniqueConstraints = {
        @UniqueConstraint(name = "IDX_ORG_TAX_UNQ", columnNames = "TAX_NUMBER"),
        @UniqueConstraint(name = "IDX_ORG_REG_UNQ", columnNames = "REGISTRATION_NUMBER")
})
public class Organization {

    @JmixGeneratedValue
    @Id
    @Column(name = "ID", nullable = false)
    private UUID id;

    @Column(name = "NAME", nullable = false)
    private String name;

    @Column(name = "TAX_NUMBER", nullable = false)
    private String taxNumber;

    @Column(name = "REGISTRATION_NUMBER", nullable = false)
    private String registrationNumber;

    @Column(name = "ESCAPE_VAT", nullable = false)
    private Boolean escapeVat = false;

    @InstanceName
    @DependsOnProperties({"name", "taxNumber"})
    public String getInstanceName() {
        if (taxNumber != null && !taxNumber.isBlank()) {
            return String.format("%s (%s)", name != null ? name : "", taxNumber).trim();
        }
        return name != null ? name : "";
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getTaxNumber() {
        return taxNumber;
    }

    public void setTaxNumber(String taxNumber) {
        this.taxNumber = taxNumber;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
    }

    public Boolean getEscapeVat() {
        return escapeVat;
    }

    public void setEscapeVat(Boolean escapeVat) {
        this.escapeVat = escapeVat;
    }
}

