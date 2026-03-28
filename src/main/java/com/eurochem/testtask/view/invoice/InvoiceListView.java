package com.eurochem.testtask.view.invoice;

import com.eurochem.testtask.entity.Invoice;
import com.eurochem.testtask.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.DialogMode;
import io.jmix.flowui.view.LookupComponent;
import io.jmix.flowui.view.StandardListView;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;

@Route(value = "invoices", layout = MainView.class)
@ViewController(id = "Invoice.list")
@ViewDescriptor(path = "invoice-list-view.xml")
@LookupComponent("invoicesDataGrid")
@DialogMode(width = "90em")
public class InvoiceListView extends StandardListView<Invoice> {
}

