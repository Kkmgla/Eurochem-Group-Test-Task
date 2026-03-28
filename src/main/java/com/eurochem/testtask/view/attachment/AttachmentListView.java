package com.eurochem.testtask.view.attachment;

import com.eurochem.testtask.entity.Attachment;
import com.eurochem.testtask.view.main.MainView;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.router.Route;
import io.jmix.core.Messages;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.download.Downloader;
import io.jmix.flowui.view.DialogMode;
import io.jmix.flowui.view.LookupComponent;
import io.jmix.flowui.view.StandardListView;
import io.jmix.flowui.view.View;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import io.jmix.flowui.view.ViewComponent;
import org.springframework.beans.factory.annotation.Autowired;

@Route(value = "attachments", layout = MainView.class)
@ViewController(id = "Attachment.list")
@ViewDescriptor(path = "attachment-list-view.xml")
@LookupComponent("attachmentsDataGrid")
@DialogMode(width = "90em")
public class AttachmentListView extends StandardListView<Attachment> {

    @ViewComponent
    private DataGrid<Attachment> attachmentsDataGrid;

    @ViewComponent
    private Button downloadButton;

    @Autowired
    private Downloader downloader;

    @Autowired
    private Notifications notifications;
    @Autowired
    private Messages messages;

    private static final int WARNING_NOTIFICATION_MS = 4500;

    @Subscribe
    public void onReady(View.ReadyEvent event) {
        attachmentsDataGrid.addSelectionListener(e -> refreshDownloadButtonState());
        refreshDownloadButtonState();
    }

    @Subscribe("downloadButton")
    public void onDownloadButtonClick(ClickEvent<Button> event) {
        Attachment a = attachmentsDataGrid.getSingleSelectedItem();
        if (a == null) {
            notifications.create(messages.getMessage(getClass(), "attachmentList.selectFirst"))
                    .withType(Notifications.Type.WARNING)
                    .withDuration(WARNING_NOTIFICATION_MS)
                    .show();
            return;
        }
        if (a.getFile() == null) {
            notifications.create(messages.getMessage(getClass(), "attachmentList.noFile"))
                    .withType(Notifications.Type.WARNING)
                    .withDuration(WARNING_NOTIFICATION_MS)
                    .show();
            return;
        }
        downloader.download(a.getFile());
    }

    private void refreshDownloadButtonState() {
        downloadButton.setEnabled(attachmentsDataGrid.getSingleSelectedItem() != null);
    }
}

