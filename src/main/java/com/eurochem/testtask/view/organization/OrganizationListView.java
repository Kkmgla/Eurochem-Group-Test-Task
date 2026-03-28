package com.eurochem.testtask.view.organization;

import com.eurochem.testtask.entity.Organization;
import com.eurochem.testtask.service.OrganizationSyncService;
import com.eurochem.testtask.view.main.MainView;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.router.Route;
import io.jmix.core.Messages;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.view.DialogMode;
import io.jmix.flowui.view.LookupComponent;
import io.jmix.flowui.view.StandardListView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import io.jmix.flowui.view.ViewComponent;
import org.springframework.beans.factory.annotation.Autowired;

@Route(value = "organizations", layout = MainView.class)
@ViewController(id = "Organization.list")
@ViewDescriptor(path = "organization-list-view.xml")
@LookupComponent("organizationsDataGrid")
@DialogMode(width = "80em")
public class OrganizationListView extends StandardListView<Organization> {

    @ViewComponent
    private Button refreshFromStubBtn;

    @Autowired
    private OrganizationSyncService syncService;

    @Autowired
    private Notifications notifications;
    @Autowired
    private Messages messages;

    @Subscribe("refreshFromStubBtn")
    public void onRefreshFromStubBtnClick(ClickEvent<Button> event) {
        OrganizationSyncService.SyncResult result = syncService.sync();
        getViewData().loadAll();

        switch (result.kind()) {
            case SUCCESS -> notifications.create(messages.formatMessage(getClass(),
                            "organizationList.syncResult", result.created(), result.updated()))
                    .show();
            case DISABLED -> notifications.create(messages.getMessage(getClass(), "organizationList.syncDisabled"))
                    .withType(Notifications.Type.WARNING)
                    .show();
            case ERROR -> notifications.create(messages.formatMessage(getClass(),
                            "organizationList.syncError", result.errorDetail() != null ? result.errorDetail() : ""))
                    .withType(Notifications.Type.ERROR)
                    .show();
        }
    }
}

