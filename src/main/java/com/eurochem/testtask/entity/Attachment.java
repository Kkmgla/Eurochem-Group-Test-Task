package com.eurochem.testtask.entity;

import io.jmix.core.FileRef;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.DependsOnProperties;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixProperty;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.UUID;

@JmixEntity
@Entity
@Table(name = "ATTACHMENT")
public class Attachment {

    @JmixGeneratedValue
    @Id
    @Column(name = "ID", nullable = false)
    private UUID id;

    @Column(name = "FILE_REF", nullable = false, length = 1024)
    private FileRef file;

    @ManyToOne
    @JoinColumn(name = "CONTRACT_ID")
    private Contract contract;

    @ManyToOne
    @JoinColumn(name = "INVOICE_ID")
    private Invoice invoice;

    @ManyToOne
    @JoinColumn(name = "CERTIFICATE_ID")
    private ServiceCompletionCertificate certificate;

    @InstanceName
    @DependsOnProperties({"file"})
    public String getInstanceName() {
        return getFileName();
    }

    @JmixProperty
    public String getFileName() {
        if (file == null) {
            return "";
        }
        // FileRef keeps original file name; fallback to toString for safety.
        return file.getFileName() != null ? file.getFileName() : file.toString();
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public FileRef getFile() {
        return file;
    }

    public void setFile(FileRef file) {
        this.file = file;
    }

    public Contract getContract() {
        return contract;
    }

    public void setContract(Contract contract) {
        this.contract = contract;
    }

    public Invoice getInvoice() {
        return invoice;
    }

    public void setInvoice(Invoice invoice) {
        this.invoice = invoice;
    }

    public ServiceCompletionCertificate getCertificate() {
        return certificate;
    }

    public void setCertificate(ServiceCompletionCertificate certificate) {
        this.certificate = certificate;
    }
}

