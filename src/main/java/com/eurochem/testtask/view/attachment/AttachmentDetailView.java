package com.eurochem.testtask.view.attachment;

import com.eurochem.testtask.entity.Attachment;
import com.eurochem.testtask.entity.Contract;
import com.eurochem.testtask.entity.Invoice;
import com.eurochem.testtask.entity.ServiceCompletionCertificate;
import com.eurochem.testtask.view.main.MainView;
import com.vaadin.flow.component.AbstractField;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.component.valuepicker.EntityPicker;
import io.jmix.flowui.view.EditedEntityContainer;
import io.jmix.flowui.view.StandardDetailView.ValidationEvent;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import io.jmix.flowui.view.ViewComponent;

@Route(value = "attachments/:id", layout = MainView.class)
@ViewController(id = "Attachment.detail")
@ViewDescriptor(path = "attachment-detail-view.xml")
@EditedEntityContainer("attachmentDc")
public class AttachmentDetailView extends StandardDetailView<Attachment> {

    @ViewComponent
    private EntityPicker<Contract> contractField;

    @ViewComponent
    private EntityPicker<Invoice> invoiceField;

    @ViewComponent
    private EntityPicker<ServiceCompletionCertificate> certificateField;

    @Subscribe
    public void onReady(ReadyEvent event) {
        updateOwnerFieldStates();
    }

    @Subscribe("contractField")
    public void onContractFieldValueChange(AbstractField.ComponentValueChangeEvent<EntityPicker<Contract>, Contract> event) {
        if (event.isFromClient()) {
            updateOwnerFieldStates();
        }
    }

    @Subscribe("invoiceField")
    public void onInvoiceFieldValueChange(AbstractField.ComponentValueChangeEvent<EntityPicker<Invoice>, Invoice> event) {
        if (event.isFromClient()) {
            updateOwnerFieldStates();
        }
    }

    @Subscribe("certificateField")
    public void onCertificateFieldValueChange(AbstractField.ComponentValueChangeEvent<EntityPicker<ServiceCompletionCertificate>, ServiceCompletionCertificate> event) {
        if (event.isFromClient()) {
            updateOwnerFieldStates();
        }
    }

    @Subscribe
    public void onValidation(ValidationEvent event) {
        Attachment a = getEditedEntity();
        int owners =
                (a.getContract() != null ? 1 : 0)
                        + (a.getInvoice() != null ? 1 : 0)
                        + (a.getCertificate() != null ? 1 : 0);
        if (owners != 1) {
            event.getErrors().add("Select exactly one owner: Contract OR Invoice OR Certificate.");
        }
    }

    private void updateOwnerFieldStates() {
        Attachment a = getEditedEntity();
        boolean hasContract = a.getContract() != null;
        boolean hasInvoice = a.getInvoice() != null;
        boolean hasCertificate = a.getCertificate() != null;

        // If one owner is selected, block the others.
        if (hasContract) {
            invoiceField.setValue(null);
            certificateField.setValue(null);
        } else if (hasInvoice) {
            contractField.setValue(null);
            certificateField.setValue(null);
        } else if (hasCertificate) {
            contractField.setValue(null);
            invoiceField.setValue(null);
        }

        hasContract = a.getContract() != null;
        hasInvoice = a.getInvoice() != null;
        hasCertificate = a.getCertificate() != null;

        contractField.setReadOnly(hasInvoice || hasCertificate);
        invoiceField.setReadOnly(hasContract || hasCertificate);
        certificateField.setReadOnly(hasContract || hasInvoice);
    }
}

