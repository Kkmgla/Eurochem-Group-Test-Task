package com.eurochem.testtask.view.stage;

import com.eurochem.testtask.entity.Contract;
import com.eurochem.testtask.entity.InvoiceStatus;
import com.eurochem.testtask.entity.ServiceCompletionCertificate;
import com.eurochem.testtask.entity.Stage;
import com.eurochem.testtask.entity.Status;
import com.eurochem.testtask.service.DocumentCalculationService;
import com.eurochem.testtask.service.OverdueService;
import com.eurochem.testtask.service.StatusService;
import com.eurochem.testtask.service.invoice.StageInvoiceGenerationService;
import com.eurochem.testtask.view.main.MainView;
import com.vaadin.flow.component.AbstractField;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.datetimepicker.DateTimePicker;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.component.valuepicker.EntityPicker;
import io.jmix.core.DataManager;
import io.jmix.core.EntityStates;
import io.jmix.core.Messages;
import io.jmix.flowui.Dialogs;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.app.inputdialog.DialogActions;
import io.jmix.flowui.app.inputdialog.DialogOutcome;
import io.jmix.flowui.app.inputdialog.InputDialog;
import io.jmix.flowui.app.inputdialog.InputParameter;
import io.jmix.flowui.view.*;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Route(value = "stages/:id", layout = MainView.class)
@ViewController(id = "Stage.detail")
@ViewDescriptor(path = "stage-detail-view.xml")
@EditedEntityContainer("stageDc")
public class StageDetailView extends StandardDetailView<Stage> {

    @Autowired
    private DataManager dataManager;

    @Autowired
    private DocumentCalculationService calculationService;

    @Autowired
    private EntityStates entityStates;

    @Autowired
    private StatusService statusService;

    @Autowired
    private Notifications notifications;
    @Autowired
    private Messages messages;
    @Autowired
    private OverdueService overdueService;
    @Autowired
    private StageInvoiceGenerationService stageInvoiceGenerationService;
    @Autowired
    private Dialogs dialogs;

    @ViewComponent
    private Button generateInvoicesBtn;
    @ViewComponent
    private Button generateCertificateBtn;
    @ViewComponent
    private EntityPicker<Contract> contractField;
    @ViewComponent
    private DateTimePicker dateFromField;

    @Subscribe
    public void onBeforeShow(View.BeforeShowEvent event) {
        Stage s = getEditedEntity();
        if (!isStageRowInDatabase(s)) {
            return;
        }
        synchronizeStageStatusWithContractIfNeeded();
        overdueService.checkAndApplyStageOverdue(s.getId());
        reloadStageWithInvoices();
        updateGenerateInvoicesBtn();
        updateGenerateCertificateBtn();
    }

    @Subscribe
    public void onInitEntity(InitEntityEvent<Stage> event) {
        Status statusNew = dataManager.load(Status.class)
                .query("select s from Status s where s.code = :code")
                .parameter("code", "new")
                .one();
        event.getEntity().setStatus(statusNew);
    }

    @Subscribe
    public void onReady(ReadyEvent event) {
        updateGenerateInvoicesBtn();
        updateGenerateCertificateBtn();
    }

    @Subscribe("contractField")
    public void onContractFieldComponentValueChange(AbstractField.ComponentValueChangeEvent<EntityPicker<Contract>, Contract> event) {
        updateGenerateInvoicesBtn();
    }

    @Subscribe("dateFromField")
    public void onDateFromFieldValueChange(AbstractField.ComponentValueChangeEvent<DateTimePicker, LocalDateTime> event) {
        updateGenerateInvoicesBtn();
    }

    @Subscribe
    public void onAfterSave(AfterSaveEvent event) {
        reloadStageWithInvoices();
        updateGenerateInvoicesBtn();
        updateGenerateCertificateBtn();
    }

    @Subscribe("generateInvoicesBtn")
    public void onGenerateInvoicesBtnClick(ClickEvent<Button> event) {
        Stage stage = getEditedEntity();
        if (!isStageRowInDatabase(stage)) {
            notifications.create(messages.getMessage(getClass(), "stageDetail.saveFirst"))
                    .withType(Notifications.Type.WARNING)
                    .show();
            return;
        }
        synchronizeStageStatusWithContractIfNeeded();
        reloadStageWithInvoices();
        stage = getEditedEntity();

        String blocking = blockingReasonForInvoiceGeneration(stage);
        if (blocking != null) {
            notifications.create(blocking).withType(Notifications.Type.WARNING).show();
            return;
        }

        dialogs.createInputDialog(this)
                .withHeader(messages.getMessage(getClass(), "stageDetail.generateInvoicesDialogTitle"))
                .withParameters(
                        InputParameter.intParameter("invoiceCount")
                                .withLabel(messages.getMessage(getClass(), "stageDetail.invoiceCountLabel"))
                                .withRequired(true))
                .withActions(DialogActions.OK_CANCEL)
                .withCloseListener(this::onGenerateInvoicesDialogClose)
                .open();
    }

    private void onGenerateInvoicesDialogClose(InputDialog.InputDialogCloseEvent closeEvent) {
        if (!closeEvent.closedWith(DialogOutcome.OK)) {
            return;
        }
        Integer count = closeEvent.getValue("invoiceCount");
        if (count == null || count <= 0) {
            notifications.create(messages.getMessage(getClass(), "stageDetail.invoiceCountInvalid"))
                    .withType(Notifications.Type.WARNING)
                    .show();
            return;
        }
        Stage stage = getEditedEntity();
        try {
            int created = stageInvoiceGenerationService.generateInvoices(stage.getId(), count);
            notifications.create(messages.formatMessage(getClass(), "stageDetail.invoicesCreated", created))
                    .withType(Notifications.Type.SUCCESS)
                    .show();
            reloadStageWithInvoices();
            updateGenerateInvoicesBtn();
            updateGenerateCertificateBtn();
        } catch (Exception ex) {
            notifications.create(ex.getMessage())
                    .withType(Notifications.Type.ERROR)
                    .show();
        }
    }

    @Subscribe("generateCertificateBtn")
    public void onGenerateCertificateBtnClick(ClickEvent<Button> event) {
        Stage stage = getEditedEntity();
        if (entityStates.isNew(stage)) {
            notifications.create(messages.getMessage(getClass(), "stageDetail.saveFirst"))
                    .withType(Notifications.Type.WARNING)
                    .show();
            return;
        }
        if (stage.getCertificate() != null) {
            getUI().ifPresent(ui -> ui.navigate("certificates/" + stage.getCertificate().getId()));
            return;
        }
        if (!allInvoicesPaid(stage)) {
            notifications.create(messages.getMessage(getClass(), "stageDetail.invoicesMustBePaid"))
                    .withType(Notifications.Type.WARNING)
                    .show();
            return;
        }

        ServiceCompletionCertificate cert = dataManager.create(ServiceCompletionCertificate.class);
        cert.setStage(stage);
        cert.setStatus(statusService.getRequired("on_approval"));
        cert.setVat(stage.getVat());
        cert.setAmount(stage.getAmount());
        cert.setTotalAmount(stage.getTotalAmount());
        cert.setDescription(calculationService.certificateDescription(stage.getName()));
        dataManager.save(cert);

        getUI().ifPresent(ui -> ui.navigate("certificates/" + cert.getId()));
    }

    @Subscribe
    public void onBeforeSave(BeforeSaveEvent event) {
        Stage s = getEditedEntity();
        if (calculationService.canCalculate(s.getAmount(), s.getVat())) {
            s.setTotalAmount(calculationService.calculateTotalAmount(s.getAmount(), s.getVat()));
        }
    }

    private void reloadStageWithInvoices() {
        Stage s = getEditedEntity();
        if (!isStageRowInDatabase(s)) {
            return;
        }
        Stage fresh = dataManager.load(Stage.class)
                .query("select distinct s from Stage s left join fetch s.invoices where s.id = :id")
                .parameter("id", s.getId())
                .one();
        getEditedEntityContainer().setItem(fresh);
    }

    private void synchronizeStageStatusWithContractIfNeeded() {
        Stage s = getEditedEntity();
        if (!isStageRowInDatabase(s) || s.getContract() == null || s.getContract().getId() == null) {
            return;
        }
        String st = s.getStatus() != null ? s.getStatus().getCode() : null;
        if (!"new".equals(st)) {
            return;
        }
        Contract contract = dataManager.load(Contract.class).id(s.getContract().getId()).one();
        if (contract.getStatus() == null || !"active".equals(contract.getStatus().getCode())) {
            return;
        }
        Stage toSave = dataManager.load(Stage.class).id(s.getId()).one();
        toSave.setStatus(statusService.getRequired("active"));
        dataManager.save(toSave);
        getEditedEntityContainer().setItem(toSave);
    }

    private void updateGenerateInvoicesBtn() {
        Stage stage = getEditedEntity();
        if (stage == null || !isStageRowInDatabase(stage)) {
            generateInvoicesBtn.setEnabled(false);
            return;
        }
        String st = resolveStageStatusCode(stage);
        if ("exprired".equals(st) || "canceled".equals(st) || "completed".equals(st)) {
            generateInvoicesBtn.setEnabled(false);
            return;
        }
        if (invoiceCount(stage) > 0) {
            generateInvoicesBtn.setEnabled(false);
            return;
        }
        generateInvoicesBtn.setEnabled(true);
    }

    private boolean isStageRowInDatabase(Stage stage) {
        UUID id = stage != null ? stage.getId() : null;
        if (id == null) {
            return false;
        }
        return dataManager.load(Stage.class).id(id).optional().isPresent();
    }

    private String resolveStageStatusCode(Stage stage) {
        if (stage.getStatus() != null && stage.getStatus().getCode() != null) {
            return stage.getStatus().getCode();
        }
        if (stage.getId() == null) {
            return null;
        }
        return dataManager.loadValue("select s.status.code from Stage s where s.id = :id", String.class)
                .parameter("id", stage.getId())
                .optional()
                .orElse(null);
    }

    private String blockingReasonForInvoiceGeneration(Stage stage) {
        if (!isStageRowInDatabase(stage)) {
            return messages.getMessage(getClass(), "stageDetail.saveFirst");
        }
        String st = resolveStageStatusCode(stage);
        if ("exprired".equals(st) || "canceled".equals(st) || "completed".equals(st)) {
            return messages.getMessage(getClass(), "stageDetail.generateInvoicesWrongStageStatus");
        }
        if (invoiceCount(stage) > 0) {
            return messages.getMessage(getClass(), "stageDetail.generateInvoicesAlreadyHave");
        }
        if (!StageInvoiceGenerationService.isStageStartDateReached(stage.getDateFrom())) {
            return messages.getMessage(getClass(), "stageDetail.generateInvoicesDateNotReached");
        }
        if (stage.getContract() == null || stage.getContract().getId() == null) {
            return messages.getMessage(getClass(), "stageDetail.generateInvoicesNoContract");
        }
        long activeRow = dataManager.loadValue(
                        "select count(c) from Contract c where c.id = :id and c.status.code = 'active'",
                        Long.class)
                .parameter("id", stage.getContract().getId())
                .one();
        if (activeRow == 0) {
            return messages.getMessage(getClass(), "stageDetail.generateInvoicesContractNotActive");
        }
        if (!Objects.equals("active", st) && !Objects.equals("new", st)) {
            return messages.getMessage(getClass(), "stageDetail.generateInvoicesWrongStageStatus");
        }
        return null;
    }

    private void updateGenerateCertificateBtn() {
        Stage stage = getEditedEntity();
        boolean saved = !entityStates.isNew(stage);
        String st = stage.getStatus() != null ? stage.getStatus().getCode() : null;
        boolean active = "active".equals(st);
        boolean notExpired = !"exprired".equals(st);
        generateCertificateBtn.setEnabled(saved && active && notExpired && invoiceCount(stage) >= 1 && allInvoicesPaid(stage));
    }

    private long invoiceCount(Stage stage) {
        if (stage == null || stage.getId() == null) {
            return 0;
        }
        return dataManager.loadValue("select count(i) from Invoice i where i.stage.id = :stageId", Long.class)
                .parameter("stageId", stage.getId())
                .one();
    }

    private boolean allInvoicesPaid(Stage stage) {
        if (stage == null || stage.getId() == null) {
            return false;
        }
        var statuses = dataManager.loadValue(
                        "select i.status from Invoice i where i.stage.id = :stageId",
                        InvoiceStatus.class)
                .parameter("stageId", stage.getId())
                .list();
        return !statuses.isEmpty() && statuses.stream().allMatch(s -> s == InvoiceStatus.PAID);
    }
}
