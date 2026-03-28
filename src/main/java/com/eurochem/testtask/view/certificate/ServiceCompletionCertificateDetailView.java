package com.eurochem.testtask.view.certificate;

import com.eurochem.testtask.entity.ServiceCompletionCertificate;
import com.eurochem.testtask.entity.Status;
import com.eurochem.testtask.service.DocumentCalculationService;
import com.eurochem.testtask.service.DocumentExportService;
import com.eurochem.testtask.entity.User;
import com.eurochem.testtask.process.CertificateProcessStep;
import com.eurochem.testtask.service.CertificateWorkflowService;
import com.eurochem.testtask.service.CurrentApplicationUserService;
import com.eurochem.testtask.service.OverdueService;
import com.eurochem.testtask.view.main.MainView;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.router.Route;
import io.jmix.core.DataManager;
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
import java.util.UUID;

@Route(value = "certificates/:id", layout = MainView.class)
@ViewController(id = "ServiceCompletionCertificate.detail")
@ViewDescriptor(path = "certificate-detail-view.xml")
@EditedEntityContainer("certificateDc")
public class ServiceCompletionCertificateDetailView extends StandardDetailView<ServiceCompletionCertificate> {

    @Autowired
    private DataManager dataManager;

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
    private CertificateWorkflowService certificateWorkflowService;
    @Autowired
    private CurrentApplicationUserService currentApplicationUserService;
    @Autowired
    private OverdueService overdueService;

    @ViewComponent
    private Button downloadCertificatePdfBtn;

    @ViewComponent
    private Button confirmReceiptBtn;

    @ViewComponent
    private EntityPicker<?> stageField;

    @Subscribe
    public void onInitEntity(StandardDetailView.InitEntityEvent<ServiceCompletionCertificate> event) {
        Status onApproval = dataManager.load(Status.class)
                .query("select s from Status s where s.code = :code")
                .parameter("code", "on_approval")
                .one();
        event.getEntity().setStatus(onApproval);
    }

    @Subscribe
    public void onReady(ReadyEvent event) {
        updateUiState();
    }

    @Subscribe
    public void onAfterSave(AfterSaveEvent event) {
        ServiceCompletionCertificate c = getEditedEntity();
        if (!entityStates.isNew(c) && c.getId() != null) {
            certificateWorkflowService.scheduleCustomerConfirmTaskIfNeeded(c.getId());
        }
        updateUiState();
    }

    @Subscribe("downloadCertificatePdfBtn")
    public void onDownloadCertificatePdfBtnClick(ClickEvent<Button> event) {
        ServiceCompletionCertificate c = getEditedEntity();
        if (entityStates.isNew(c)) {
            notifications.create(messages.getMessage(getClass(), "certificateDetail.saveFirst"))
                    .withType(Notifications.Type.WARNING)
                    .show();
            return;
        }
        byte[] bytes = exportService.certificatePdf(c);
        String name = c.getNumber() != null ? ("certificate-" + c.getNumber()) : "certificate";
        downloader.download(bytes, name + ".pdf", DownloadFormat.PDF);
    }

    @Subscribe("confirmReceiptBtn")
    public void onConfirmReceiptBtnClick(ClickEvent<Button> event) {
        ServiceCompletionCertificate c = getEditedEntity();
        if (entityStates.isNew(c)) {
            notifications.create(messages.getMessage(getClass(), "certificateDetail.saveFirst"))
                    .withType(Notifications.Type.WARNING)
                    .show();
            return;
        }
        User user = currentApplicationUserService.currentUser().orElse(null);
        if (user == null) {
            notifications.create("Not a User").withType(Notifications.Type.ERROR).show();
            return;
        }
        try {
            certificateConfirmReceiptWithOverdue(c.getId(), user);
            getViewData().getDataContext().clear();
            getViewData().loadAll();
            updateUiState();
        } catch (Exception ex) {
            notifications.create(ex.getMessage()).withType(Notifications.Type.ERROR).show();
        }
    }

    private void certificateConfirmReceiptWithOverdue(UUID certificateId, User user) {
        certificateWorkflowService.confirmReceipt(certificateId, user);
        ServiceCompletionCertificate fresh = dataManager.load(ServiceCompletionCertificate.class).id(certificateId).one();
        if (fresh.getStage() != null) {
            overdueService.checkAndApplyStageOverdue(fresh.getStage().getId());
        }
    }

    @Subscribe
    public void onBeforeSave(BeforeSaveEvent event) {
        ServiceCompletionCertificate c = getEditedEntity();
        if (c.getStage() != null) {
            if (c.getStage().getVat() != null) {
                c.setVat(c.getStage().getVat());
            }
            if (c.getStage().getAmount() != null) {
                c.setAmount(c.getStage().getAmount());
            }
            if (c.getStage().getTotalAmount() != null) {
                c.setTotalAmount(c.getStage().getTotalAmount());
            }
            if (c.getStage().getName() != null) {
                c.setDescription(calculationService.certificateDescription(c.getStage().getName()));
            }
        }
        if (calculationService.canCalculate(c.getAmount(), c.getVat())) {
            c.setTotalAmount(calculationService.calculateTotalAmount(c.getAmount(), c.getVat()));
        }
    }

    private void updateUiState() {
        ServiceCompletionCertificate c = getEditedEntity();
        boolean saved = !entityStates.isNew(c);
        stageField.setReadOnly(saved);

        String code = c.getStatus() != null ? c.getStatus().getCode() : null;
        confirmReceiptBtn.setVisible(false);
        if (!saved || !"on_approval".equals(code)) {
            return;
        }
        User me = currentApplicationUserService.currentUser().orElse(null);
        if (me == null) {
            return;
        }
        var task = certificateWorkflowService.findOpenCertTask(c.getId());
        if (task.isEmpty() || task.get().getAssignee() == null) {
            return;
        }
        if (!Objects.equals(task.get().getAssignee().getId(), me.getId())) {
            return;
        }
        if (!CertificateProcessStep.CUSTOMER_CONFIRM_RECEIPT.equals(task.get().getStepCode())) {
            return;
        }
        confirmReceiptBtn.setVisible(true);
    }
}

