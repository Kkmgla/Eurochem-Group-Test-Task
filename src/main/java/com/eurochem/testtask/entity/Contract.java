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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@JmixEntity
@Entity
@Table(name = "CONTRACT", uniqueConstraints = {
        @UniqueConstraint(name = "IDX_CONTRACT_NUMBER_UNQ", columnNames = "NUMBER")
})
public class Contract {

    @JmixGeneratedValue
    @Id
    @Column(name = "ID", nullable = false)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "CUSTOMER_ID", nullable = false)
    private Organization customer;

    @ManyToOne(optional = false)
    @JoinColumn(name = "PERFORMER_ID", nullable = false)
    private Organization performer;

    @ManyToOne(optional = false)
    @JoinColumn(name = "CUSTOMER_RESPONSIBLE_ID", nullable = false)
    private User customerResponsible;

    @ManyToOne(optional = false)
    @JoinColumn(name = "PERFORMER_RESPONSIBLE_ID", nullable = false)
    private User performerResponsible;

    @ManyToOne(optional = false)
    @JoinColumn(name = "STATUS_ID", nullable = false)
    private Status status;

    @Column(name = "NUMBER", nullable = false, unique = true)
    private String number;

    @Column(name = "SIGNED_DATE")
    private LocalDateTime signedDate;

    @Column(name = "TYPE", nullable = false)
    private ContractType type;

    @Column(name = "DATE_FROM", nullable = false)
    private LocalDateTime dateFrom;

    @Column(name = "DATE_TO")
    private LocalDateTime dateTo;

    @Column(name = "AMOUNT", nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "VAT", nullable = false, precision = 5, scale = 2)
    private BigDecimal vat;

    @Column(name = "TOTAL_AMOUNT", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "CUSTOMER_SIGNER", nullable = false)
    private String customerSigner;

    @Column(name = "PERFORMER_SIGNER", nullable = false)
    private String performerSigner;

    @OneToMany(mappedBy = "contract")
    private List<Stage> stages;

    @OneToMany(mappedBy = "contract")
    private List<Attachment> attachments;

    @InstanceName
    @DependsOnProperties({"number"})
    public String getInstanceName() {
        return number != null ? number : "";
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public Organization getCustomer() {
        return customer;
    }

    public void setCustomer(Organization customer) {
        this.customer = customer;
    }

    public Organization getPerformer() {
        return performer;
    }

    public void setPerformer(Organization performer) {
        this.performer = performer;
    }

    public User getCustomerResponsible() {
        return customerResponsible;
    }

    public void setCustomerResponsible(User customerResponsible) {
        this.customerResponsible = customerResponsible;
    }

    public User getPerformerResponsible() {
        return performerResponsible;
    }

    public void setPerformerResponsible(User performerResponsible) {
        this.performerResponsible = performerResponsible;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public String getNumber() {
        return number;
    }

    public void setNumber(String number) {
        this.number = number;
    }

    public LocalDateTime getSignedDate() {
        return signedDate;
    }

    public void setSignedDate(LocalDateTime signedDate) {
        this.signedDate = signedDate;
    }

    public ContractType getType() {
        return type;
    }

    public void setType(ContractType type) {
        this.type = type;
    }

    public LocalDateTime getDateFrom() {
        return dateFrom;
    }

    public void setDateFrom(LocalDateTime dateFrom) {
        this.dateFrom = dateFrom;
    }

    public LocalDateTime getDateTo() {
        return dateTo;
    }

    public void setDateTo(LocalDateTime dateTo) {
        this.dateTo = dateTo;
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

    public String getCustomerSigner() {
        return customerSigner;
    }

    public void setCustomerSigner(String customerSigner) {
        this.customerSigner = customerSigner;
    }

    public String getPerformerSigner() {
        return performerSigner;
    }

    public void setPerformerSigner(String performerSigner) {
        this.performerSigner = performerSigner;
    }

    public List<Stage> getStages() {
        return stages;
    }

    public void setStages(List<Stage> stages) {
        this.stages = stages;
    }

    public List<Attachment> getAttachments() {
        return attachments;
    }

    public void setAttachments(List<Attachment> attachments) {
        this.attachments = attachments;
    }
}

