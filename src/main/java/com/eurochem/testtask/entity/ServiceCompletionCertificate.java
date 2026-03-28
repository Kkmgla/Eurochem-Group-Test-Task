package com.eurochem.testtask.entity;

import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.JmixEntity;
import io.jmix.core.metamodel.annotation.DependsOnProperties;
import io.jmix.core.metamodel.annotation.InstanceName;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@JmixEntity
@Entity
@Table(name = "SERVICE_COMPLETION_CERTIFICATE", uniqueConstraints = {
        @UniqueConstraint(name = "IDX_CERT_STAGE_NUMBER_UNQ", columnNames = {"STAGE_ID", "NUMBER"})
})
public class ServiceCompletionCertificate {

    @JmixGeneratedValue
    @Id
    @Column(name = "ID", nullable = false)
    private UUID id;

    @OneToOne
    @JoinColumn(name = "STAGE_ID", nullable = false)
    private Stage stage;

    @ManyToOne(optional = false)
    @JoinColumn(name = "STATUS_ID", nullable = false)
    private Status status;

    @Column(name = "NUMBER", nullable = false)
    private Integer number;

    @Column(name = "DATE")
    private LocalDateTime date;

    @Column(name = "AMOUNT", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "VAT", nullable = false, precision = 5, scale = 2)
    private BigDecimal vat;

    @Column(name = "TOTAL_AMOUNT", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "DESCRIPTION", nullable = false, length = 1024)
    private String description;

    @OneToMany(mappedBy = "certificate")
    private List<Attachment> attachments;

    @InstanceName
    @DependsOnProperties({"stage", "number"})
    public String getInstanceName() {
        String num = number != null ? String.valueOf(number) : "";
        if (stage != null) {
            return String.format("%s — Акт #%s", stage.getInstanceName(), num).trim();
        }
        return num.isBlank() ? "" : ("Акт #" + num);
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public Stage getStage() {
        return stage;
    }

    public void setStage(Stage stage) {
        this.stage = stage;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public Integer getNumber() {
        return number;
    }

    public void setNumber(Integer number) {
        this.number = number;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public void setDate(LocalDateTime date) {
        this.date = date;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public BigDecimal getVat() {
        return vat;
    }

    public void setVat(BigDecimal vat) {
        this.vat = vat;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public List<Attachment> getAttachments() {
        return attachments;
    }

    public void setAttachments(List<Attachment> attachments) {
        this.attachments = attachments;
    }
}

