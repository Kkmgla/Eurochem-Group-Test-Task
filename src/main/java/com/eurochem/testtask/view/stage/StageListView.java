package com.eurochem.testtask.view.stage;

import com.eurochem.testtask.entity.Stage;
import com.eurochem.testtask.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.DialogMode;
import io.jmix.flowui.view.LookupComponent;
import io.jmix.flowui.view.StandardListView;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;

@Route(value = "stages", layout = MainView.class)
@ViewController(id = "Stage.list")
@ViewDescriptor(path = "stage-list-view.xml")
@LookupComponent("stagesDataGrid")
@DialogMode(width = "90em")
public class StageListView extends StandardListView<Stage> {
}

