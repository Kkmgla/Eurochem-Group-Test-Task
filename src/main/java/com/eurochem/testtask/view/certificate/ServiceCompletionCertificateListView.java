package com.eurochem.testtask.view.certificate;

import com.eurochem.testtask.entity.ServiceCompletionCertificate;
import com.eurochem.testtask.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.DialogMode;
import io.jmix.flowui.view.LookupComponent;
import io.jmix.flowui.view.StandardListView;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;

@Route(value = "certificates", layout = MainView.class)
@ViewController(id = "ServiceCompletionCertificate.list")
@ViewDescriptor(path = "certificate-list-view.xml")
@LookupComponent("certificatesDataGrid")
@DialogMode(width = "90em")
public class ServiceCompletionCertificateListView extends StandardListView<ServiceCompletionCertificate> {
}

