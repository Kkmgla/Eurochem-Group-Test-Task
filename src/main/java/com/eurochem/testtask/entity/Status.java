package com.eurochem.testtask.entity;

import io.jmix.core.metamodel.annotation.JmixEntity;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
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
@Table(name = "STATUS",
        uniqueConstraints = @UniqueConstraint(name = "IDX_STATUS_CODE_UNQ", columnNames = "CODE"))
public class Status {

    @JmixGeneratedValue
    @Id
    @Column(name = "ID", nullable = false)
    private UUID id;

    @Column(name = "CODE", nullable = false, unique = true)
    private String code;

    @Column(name = "NAME", nullable = false)
    private String name;

    @InstanceName
    @DependsOnProperties({"code", "name"})
    public String getInstanceName() {
        if (name != null && !name.isBlank()) {
            return name;
        }
        return code != null ? code : "";
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}

