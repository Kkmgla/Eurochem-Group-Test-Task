package com.eurochem.testtask.view.contract;

import com.eurochem.testtask.entity.Contract;
import com.eurochem.testtask.service.DocumentExportService;
import com.eurochem.testtask.view.main.MainView;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.datetimepicker.DateTimePicker;
import com.vaadin.flow.router.Route;
import io.jmix.core.DataManager;
import io.jmix.core.Messages;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.download.DownloadFormat;
import io.jmix.flowui.download.Downloader;
import io.jmix.flowui.view.DialogMode;
import io.jmix.flowui.view.LookupComponent;
import io.jmix.flowui.view.StandardListView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import io.jmix.flowui.view.ViewComponent;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;
import java.util.List;

@Route(value = "contracts", layout = MainView.class)
@ViewController(id = "Contract.list")
@ViewDescriptor(path = "contract-list-view.xml")
@LookupComponent("contractsDataGrid")
@DialogMode(width = "90em")
public class ContractListView extends StandardListView<Contract> {

    @Autowired
    private DataManager dataManager;
    @Autowired
    private DocumentExportService exportService;
    @Autowired
    private Downloader downloader;
    @Autowired
    private Notifications notifications;
    @Autowired
    private Messages messages;

    @ViewComponent
    private DateTimePicker dateFromFilterField;
    @ViewComponent
    private DateTimePicker dateToFilterField;

    @Subscribe("exportPeriodXlsxBtn")
    public void onExportPeriodXlsxBtnClick(ClickEvent<Button> event) {
        LocalDateTime from = dateFromFilterField.getValue();
        LocalDateTime to = dateToFilterField.getValue();
        if (from == null || to == null) {
            notifications.create(messages.getMessage(getClass(), "contractList.selectPeriod"))
                    .withType(Notifications.Type.WARNING)
                    .show();
            return;
        }
        if (from.isAfter(to)) {
            notifications.create(messages.getMessage(getClass(), "contractList.invalidPeriod"))
                    .withType(Notifications.Type.WARNING)
                    .show();
            return;
        }

        List<Contract> contracts = dataManager.load(Contract.class)
                .query("select c from Contract c "
                        + "where c.dateTo is not null "
                        + "and c.dateFrom >= :from and c.dateFrom <= :to "
                        + "and c.dateTo >= :from and c.dateTo <= :to "
                        + "order by c.dateTo asc")
                .parameter("from", from)
                .parameter("to", to)
                .list();

        byte[] bytes = exportService.contractsXlsx(contracts, from, to);
        downloader.download(bytes, "contracts-period.xlsx", DownloadFormat.XLSX);
    }
}

