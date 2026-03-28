package com.eurochem.testtask.view.status;

import com.eurochem.testtask.entity.Status;
import com.eurochem.testtask.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.DialogMode;
import io.jmix.flowui.view.LookupComponent;
import io.jmix.flowui.view.StandardListView;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;

@Route(value = "statuses", layout = MainView.class)
@ViewController(id = "Status.list")
@ViewDescriptor(path = "status-list-view.xml")
@LookupComponent("statusesDataGrid")
@DialogMode(width = "64em")
public class StatusListView extends StandardListView<Status> {
}

