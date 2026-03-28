package com.eurochem.testtask.view.invoice;

import com.eurochem.testtask.entity.Invoice;
import com.eurochem.testtask.entity.InvoiceStatus;
import com.eurochem.testtask.entity.ProcessTask;
import com.eurochem.testtask.entity.User;
import com.eurochem.testtask.process.InvoiceProcessAction;
import com.eurochem.testtask.process.InvoiceProcessStep;
import com.eurochem.testtask.service.CurrentApplicationUserService;
import com.eurochem.testtask.service.DocumentCalculationService;
import com.eurochem.testtask.service.DocumentExportService;
import com.eurochem.testtask.service.InvoiceWorkflowService;
import com.eurochem.testtask.service.OverdueService;
import com.eurochem.testtask.view.main.MainView;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.router.Route;
import io.jmix.core.EntityStates;
import io.jmix.core.Messages;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.component.valuepicker.EntityPicker;
import io.jmix.flowui.download.DownloadFormat;
import io.jmix.flowui.download.Downloader;
import io.jmix.flowui.view.EditedEntityContainer;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import io.jmix.flowui.view.ViewComponent;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Objects;
import java.util.Optional;

@Route(value = "invoices/:id", layout = MainView.class)
@ViewController(id = "Invoice.detail")
@ViewDescriptor(path = "invoice-detail-view.xml")
@EditedEntityContainer("invoiceDc")
public class InvoiceDetailView extends StandardDetailView<Invoice> {

    @Autowired
    private DocumentCalculationService calculationService;
    @Autowired
    private Downloader downloader;
    @Autowired
    private DocumentExportService exportService;
    @Autowired
    private Notifications notifications;
    @Autowired
    private EntityStates entityStates;
    @Autowired
    private Messages messages;
    @Autowired
    private InvoiceWorkflowService invoiceWorkflowService;
    @Autowired
    private OverdueService overdueService;
    @Autowired
    private CurrentApplicationUserService currentApplicationUserService;

    @ViewComponent
    private Button downloadInvoiceDocxBtn;
    @ViewComponent
    private Button declarePaymentBtn;
    @ViewComponent
    private Button confirmPaymentBtn;
    @ViewComponent
    private EntityPicker<?> stageField;

    @Subscribe
    public void onInitEntity(StandardDetailView.InitEntityEvent<Invoice> event) {
        Invoice invoice = event.getEntity();
        invoice.setStatus(InvoiceStatus.NOT_PAID);
    }

    @Subscribe
    public void onReady(ReadyEvent event) {
        updateStatusButtons();
    }

    @Subscribe
    public void onAfterSave(AfterSaveEvent event) {
        Invoice i = getEditedEntity();
        if (!entityStates.isNew(i) && i.getId() != null) {
            invoiceWorkflowService.scheduleDeclarePaymentTaskIfNeeded(i.getId());
        }
        updateStatusButtons();
    }

    @Subscribe("downloadInvoiceDocxBtn")
    public void onDownloadInvoiceDocxBtnClick(ClickEvent<Button> event) {
        Invoice i = getEditedEntity();
        if (entityStates.isNew(i)) {
            notifications.create(messages.getMessage(getClass(), "invoiceDetail.saveFirst"))
                    .withType(Notifications.Type.WARNING)
                    .show();
            return;
        }
        byte[] bytes = exportService.invoiceDocx(i);
        String name = i.getNumber() != null ? ("invoice-" + i.getNumber()) : "invoice";
        downloader.download(bytes, name + ".docx", DownloadFormat.DOCX);
    }

    @Subscribe("declarePaymentBtn")
    public void onDeclarePaymentBtnClick(ClickEvent<Button> event) {
        runInvoiceWorkflow(InvoiceProcessAction.DECLARE_PAYMENT);
    }

    @Subscribe("confirmPaymentBtn")
    public void onConfirmPaymentBtnClick(ClickEvent<Button> event) {
        runInvoiceWorkflow(InvoiceProcessAction.CONFIRM_PAYMENT);
    }

    private void runInvoiceWorkflow(String action) {
        User user = currentUser();
        if (user == null) {
            notifications.create("Current user is not a application User")
                    .withType(Notifications.Type.ERROR)
                    .show();
            return;
        }
        Invoice i = getEditedEntity();
        if (entityStates.isNew(i)) {
            notifications.create(messages.getMessage(getClass(), "invoiceDetail.saveFirst"))
                    .withType(Notifications.Type.WARNING)
                    .show();
            return;
        }
        try {
            invoiceWorkflowService.applyTransition(i.getId(), action, user);
            if (i.getStage() != null && i.getStage().getId() != null) {
                overdueService.checkAndApplyStageOverdue(i.getStage().getId());
            }
            getViewData().getDataContext().clear();
            getViewData().loadAll();
            updateStatusButtons();
        } catch (Exception ex) {
            notifications.create(ex.getMessage()).withType(Notifications.Type.ERROR).show();
        }
    }

    private User currentUser() {
        return currentApplicationUserService.currentUser().orElse(null);
    }

    private void updateStatusButtons() {
        Invoice i = getEditedEntity();
        boolean saved = !entityStates.isNew(i);
        stageField.setReadOnly(saved);

        declarePaymentBtn.setVisible(false);
        confirmPaymentBtn.setVisible(false);

        if (!saved) {
            return;
        }

        User me = currentUser();
        Optional<ProcessTask> taskOpt = invoiceWorkflowService.findOpenInvoiceTask(i.getId());
        if (taskOpt.isEmpty() || me == null || taskOpt.get().getAssignee() == null) {
            return;
        }
        ProcessTask t = taskOpt.get();
        if (!Objects.equals(t.getAssignee().getId(), me.getId())) {
            return;
        }
        if (InvoiceProcessStep.CUSTOMER_DECLARE.equals(t.getStepCode())) {
            declarePaymentBtn.setVisible(i.getStatus() == InvoiceStatus.NOT_PAID);
        } else if (InvoiceProcessStep.PERFORMER_CONFIRM.equals(t.getStepCode())) {
            confirmPaymentBtn.setVisible(i.getStatus() == InvoiceStatus.ON_APPROVAL);
        }
    }

    @Subscribe
    public void onBeforeSave(BeforeSaveEvent event) {
        Invoice invoice = getEditedEntity();
        if (invoice.getStage() != null) {
            if (invoice.getStage().getVat() != null) {
                invoice.setVat(invoice.getStage().getVat());
            }
            if (invoice.getStage().getName() != null) {
                invoice.setDescription(calculationService.invoiceDescription(invoice.getStage().getName()));
            }
        }
        if (calculationService.canCalculate(invoice.getAmount(), invoice.getVat())) {
            invoice.setTotalAmount(calculationService.calculateTotalAmount(invoice.getAmount(), invoice.getVat()));
        }
    }
}
