package com.eurochem.testtask.view.contract;

import com.eurochem.testtask.entity.Contract;
import com.eurochem.testtask.entity.Organization;
import com.eurochem.testtask.entity.ProcessTask;
import com.eurochem.testtask.entity.User;
import com.eurochem.testtask.process.ContractProcessAction;
import com.eurochem.testtask.process.ContractProcessStep;
import com.eurochem.testtask.service.ContractWorkflowService;
import com.eurochem.testtask.service.CurrentApplicationUserService;
import com.eurochem.testtask.service.DocumentCalculationService;
import com.eurochem.testtask.service.DocumentExportService;
import com.eurochem.testtask.service.OverdueService;
import com.eurochem.testtask.service.StatusService;
import com.eurochem.testtask.view.main.MainView;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.Route;
import io.jmix.core.DataManager;
import io.jmix.core.EntityStates;
import io.jmix.core.Messages;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.download.DownloadFormat;
import io.jmix.flowui.download.Downloader;
import io.jmix.flowui.model.InstanceContainer;
import io.jmix.flowui.view.EditedEntityContainer;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.flowui.view.View;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import io.jmix.flowui.view.ViewComponent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.Optional;

@Route(value = "contracts/:id", layout = MainView.class)
@ViewController(id = "Contract.detail")
@ViewDescriptor(path = "contract-detail-view.xml")
@EditedEntityContainer("contractDc")
public class ContractDetailView extends StandardDetailView<Contract> {

    @Autowired
    private StatusService statusService;
    @Autowired
    private DocumentCalculationService calculationService;
    @Autowired
    private Notifications notifications;
    @Autowired
    private Downloader downloader;
    @Autowired
    private DocumentExportService exportService;
    @Autowired
    private Messages messages;
    @Autowired
    private ContractWorkflowService contractWorkflowService;
    @Autowired
    private OverdueService overdueService;
    @Autowired
    private EntityStates entityStates;
    @Autowired
    private DataManager dataManager;
    @Autowired
    private CurrentApplicationUserService currentApplicationUserService;

    @Value("${app.default-vat:20}")
    private int defaultVatPercent;

    @ViewComponent
    private InstanceContainer<Contract> contractDc;
    @ViewComponent
    private FormLayout form;

    @ViewComponent
    private Button downloadContractXlsxBtn;
    @ViewComponent
    private Button sendToApprovalBtn;
    @ViewComponent
    private Button reworkCustomerBtn;
    @ViewComponent
    private Button activateBtn;
    @ViewComponent
    private Button completeBtn;
    @ViewComponent
    private Button cancelBtn;

    @ViewComponent
    private TextField vatField;

    @Subscribe
    public void onInitEntity(StandardDetailView.InitEntityEvent<Contract> event) {
        event.getEntity().setStatus(statusService.getRequired("new"));
    }

    @Subscribe
    public void onBeforeShow(View.BeforeShowEvent event) {
        Contract c = getEditedEntity();
        if (c.getId() == null || entityStates.isNew(c)) {
            return;
        }
        overdueService.checkAndApplyContractOverdue(c.getId());
        Contract fresh = dataManager.load(Contract.class).id(c.getId()).one();
        contractDc.setItem(fresh);
    }

    @Subscribe("customerField")
    public void onCustomerFieldValueChange(HasValue.ValueChangeEvent<Organization> event) {
        Contract c = getEditedEntity();
        if (c.getId() != null) {
            return;
        }
        Organization customer = event.getValue();
        if (customer == null) {
            return;
        }
        BigDecimal vat = Boolean.TRUE.equals(customer.getEscapeVat())
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(defaultVatPercent);
        c.setVat(vat.setScale(2, RoundingMode.HALF_UP));
        if (calculationService.canCalculate(c.getAmount(), c.getVat())) {
            c.setTotalAmount(calculationService.calculateTotalAmount(c.getAmount(), c.getVat()));
        }
    }

    @Subscribe
    public void onReady(ReadyEvent event) {
        styleButtons();
        updateTransitionButtons();
    }

    @Subscribe
    public void onAfterSave(AfterSaveEvent event) {
        Contract c = getEditedEntity();
        if (c.getId() != null && !entityStates.isNew(c)) {
            contractWorkflowService.scheduleInitialPerformerTask(c.getId());
            overdueService.checkAndApplyContractOverdue(c.getId());
            contractDc.setItem(dataManager.load(Contract.class).id(c.getId()).one());
        }
        updateTransitionButtons();
    }

    @Subscribe
    public void onBeforeSave(BeforeSaveEvent event) {
        Contract c = getEditedEntity();
        if (calculationService.canCalculate(c.getAmount(), c.getVat())) {
            c.setTotalAmount(calculationService.calculateTotalAmount(c.getAmount(), c.getVat()));
        }
    }

    @Subscribe("sendToApprovalBtn")
    public void onSendToApprovalBtnClick(ClickEvent<Button> event) {
        runWorkflow(ContractProcessAction.SEND_TO_APPROVAL);
    }

    @Subscribe("reworkCustomerBtn")
    public void onReworkCustomerBtnClick(ClickEvent<Button> event) {
        runWorkflow(ContractProcessAction.CUSTOMER_REWORK);
    }

    @Subscribe("activateBtn")
    public void onActivateBtnClick(ClickEvent<Button> event) {
        runWorkflow(ContractProcessAction.CUSTOMER_APPROVE);
    }

    @Subscribe("completeBtn")
    public void onCompleteBtnClick(ClickEvent<Button> event) {
        runWorkflow(ContractProcessAction.COMPLETE_CONTRACT);
    }

    @Subscribe("cancelBtn")
    public void onCancelBtnClick(ClickEvent<Button> event) {
        runWorkflow(ContractProcessAction.CANCEL_NEW);
    }

    @Subscribe("downloadContractXlsxBtn")
    public void onDownloadContractXlsxBtnClick(ClickEvent<Button> event) {
        Contract c = getEditedEntity();
        if (c.getId() == null) {
            notifications.create(messages.getMessage(getClass(), "contractDetail.saveFirst"))
                    .withType(Notifications.Type.WARNING)
                    .show();
            return;
        }
        byte[] bytes = exportService.contractXlsx(c);
        String name = (c.getNumber() != null && !c.getNumber().isBlank()) ? c.getNumber() : "contract";
        downloader.download(bytes, name + ".xlsx", DownloadFormat.XLSX);
    }

    private void runWorkflow(String action) {
        User user = currentUserOrWarn();
        if (user == null) {
            return;
        }
        Contract c = getEditedEntity();
        if (c.getId() == null) {
            notifications.create(messages.getMessage(getClass(), "contractDetail.saveFirst"))
                    .withType(Notifications.Type.WARNING)
                    .show();
            return;
        }
        try {
            contractWorkflowService.applyTransition(c.getId(), action, user);
            if (ContractProcessAction.CUSTOMER_APPROVE.equals(action)) {
                overdueService.checkAndApplyContractOverdue(c.getId());
            }
            Contract fresh = dataManager.load(Contract.class).id(c.getId()).one();
            contractDc.setItem(fresh);
            updateTransitionButtons();
        } catch (Exception ex) {
            notifications.create(ex.getMessage())
                    .withType(Notifications.Type.ERROR)
                    .show();
        }
    }

    private User currentUserOrWarn() {
        return currentApplicationUserService.currentUser().orElseGet(() -> {
            notifications.create("Current user is not a application User")
                    .withType(Notifications.Type.ERROR)
                    .show();
            return null;
        });
    }

    private void updateTransitionButtons() {
        Contract c = getEditedEntity();
        boolean saved = c.getId() != null && !entityStates.isNew(c);

        String code = c.getStatus() != null ? c.getStatus().getCode() : null;
        boolean terminal = "exprired".equals(code) || "completed".equals(code) || "canceled".equals(code);

        sendToApprovalBtn.setVisible(false);
        reworkCustomerBtn.setVisible(false);
        activateBtn.setVisible(false);
        completeBtn.setVisible(false);
        cancelBtn.setVisible(false);

        boolean allowEditFields = "new".equals(code) && !terminal;
        form.setEnabled(allowEditFields);

        if (!saved || terminal) {
            return;
        }

        User me = currentApplicationUserService.currentUser().orElse(null);
        Optional<ProcessTask> taskOpt = contractWorkflowService.findOpenContractTask(c.getId());
        if (taskOpt.isEmpty() || me == null || taskOpt.get().getAssignee() == null) {
            return;
        }
        ProcessTask t = taskOpt.get();
        if (!Objects.equals(t.getAssignee().getId(), me.getId())) {
            return;
        }

        String step = t.getStepCode();
        if (ContractProcessStep.PERFORMER_INITIAL.equals(step)) {
            sendToApprovalBtn.setVisible(true);
            cancelBtn.setVisible(true);
            sendToApprovalBtn.setEnabled(true);
            cancelBtn.setEnabled(true);
        } else if (ContractProcessStep.CUSTOMER_REVIEW.equals(step)) {
            activateBtn.setVisible(true);
            reworkCustomerBtn.setVisible(true);
            activateBtn.setEnabled(true);
            reworkCustomerBtn.setEnabled(true);
        } else if (ContractProcessStep.PERFORMER_CLOSE.equals(step)) {
            completeBtn.setVisible(true);
            completeBtn.setEnabled(true);
        }
    }

    private void styleButtons() {
        sendToApprovalBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        reworkCustomerBtn.addThemeVariants(ButtonVariant.LUMO_CONTRAST);
        activateBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        completeBtn.addThemeVariants(ButtonVariant.LUMO_SUCCESS);
        cancelBtn.addThemeVariants(ButtonVariant.LUMO_ERROR);
    }
}
