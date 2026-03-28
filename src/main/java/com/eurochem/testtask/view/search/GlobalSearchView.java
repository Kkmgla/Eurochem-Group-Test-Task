package com.eurochem.testtask.view.search;

import com.eurochem.testtask.entity.Attachment;
import com.eurochem.testtask.entity.Contract;
import com.eurochem.testtask.entity.Organization;
import com.eurochem.testtask.entity.Stage;
import com.eurochem.testtask.view.main.MainView;
import com.vaadin.flow.component.grid.ItemDoubleClickEvent;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.Route;
import io.jmix.core.DataManager;
import io.jmix.core.FetchPlan;
import io.jmix.core.FetchPlans;
import io.jmix.core.FileStorage;
import io.jmix.core.FileStorageLocator;
import io.jmix.core.Messages;
import io.jmix.core.entity.KeyValueEntity;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.model.KeyValueCollectionContainer;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.View;
import io.jmix.flowui.view.ViewComponent;
import org.springframework.beans.factory.annotation.Autowired;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Route(value = "search", layout = MainView.class)
@ViewController(id = "GlobalSearch.view")
@ViewDescriptor(path = "global-search-view.xml")
public class GlobalSearchView extends StandardView implements BeforeEnterObserver {

    private static final int MAX_ATTACHMENT_CONTENT_BYTES = 1_000_000;
    private static final Charset WINDOWS_1251 = Charset.forName("windows-1251");

    @Autowired
    private DataManager dataManager;
    @Autowired
    private Messages messages;
    @Autowired
    private FileStorageLocator fileStorageLocator;
    @Autowired
    private FetchPlans fetchPlans;

    @ViewComponent
    private DataGrid<KeyValueEntity> resultsGrid;

    @ViewComponent
    private KeyValueCollectionContainer resultsDc;

    @ViewComponent
    private Span hintLabel;

    private String pendingQuery;

    @Subscribe
    public void onReady(View.ReadyEvent event) {
        if (pendingQuery != null && !pendingQuery.isBlank()) {
            runSearch(pendingQuery);
        } else {
            resultsDc.getMutableItems().clear();
            hintLabel.setText("");
        }
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        QueryParameters qp = event.getLocation().getQueryParameters();
        String q = qp.getParameters().getOrDefault("q", List.of()).stream().findFirst().orElse(null);
        if (q != null && !q.isBlank()) {
            String decoded;
            try {
                decoded = java.net.URLDecoder.decode(q, java.nio.charset.StandardCharsets.UTF_8);
            } catch (Exception e) {
                decoded = q;
            }
            pendingQuery = decoded;
        } else {
            pendingQuery = null;
        }
    }

    @Subscribe("resultsGrid")
    public void onResultsGridItemDoubleClick(ItemDoubleClickEvent<KeyValueEntity> event) {
        KeyValueEntity item = event.getItem();
        if (item == null) {
            return;
        }
        String route = item.getValue("route");
        if (route == null || route.isBlank()) {
            return;
        }
        getUI().ifPresent(ui -> ui.navigate(route));
    }

    private void runSearch(String raw) {
        String q = raw != null ? raw.trim() : "";
        if (q.length() < 2) {
            resultsDc.getMutableItems().clear();
            hintLabel.setText(messages.getMessage(getClass(), "globalSearch.minLength"));
            return;
        }

        String lowerQ = q.toLowerCase(Locale.ROOT);
        String like = "%" + lowerQ + "%";
        List<SearchRow> rows = new ArrayList<>();

        rows.addAll(dataManager.load(Contract.class)
                .query("select c from Contract c where lower(c.number) like :q "
                        + "or (c.customerSigner is not null and lower(c.customerSigner) like :q) "
                        + "or (c.performerSigner is not null and lower(c.performerSigner) like :q) "
                        + "order by c.number")
                .parameter("q", like)
                .maxResults(50)
                .list()
                .stream()
                .map(c -> new SearchRow(messages.getMessage(getClass(), "globalSearch.type.contract"),
                        "", c.getInstanceName(), "contracts/" + c.getId()))
                .toList());

        rows.addAll(dataManager.load(Stage.class)
                .query("select s from Stage s where lower(s.name) like :q "
                        + "or (s.description is not null and lower(s.description) like :q) "
                        + "order by s.contract.number, s.name")
                .parameter("q", like)
                .maxResults(50)
                .list()
                .stream()
                .map(s -> new SearchRow(messages.getMessage(getClass(), "globalSearch.type.stage"),
                        "", s.getInstanceName(), "stages/" + s.getId()))
                .toList());

        rows.addAll(dataManager.load(Organization.class)
                .query("select o from Organization o where lower(o.name) like :q "
                        + "or (o.taxNumber is not null and lower(o.taxNumber) like :q) "
                        + "or (o.registrationNumber is not null and lower(o.registrationNumber) like :q) "
                        + "order by o.name")
                .parameter("q", like)
                .maxResults(50)
                .list()
                .stream()
                .map(o -> new SearchRow(messages.getMessage(getClass(), "globalSearch.type.organization"),
                        "", o.getInstanceName(), "organizations/" + o.getId()))
                .toList());

        FetchPlan attachmentOwnersPlan = fetchPlans.builder(Attachment.class)
                .addFetchPlan(FetchPlan.BASE)
                .add("contract", fp -> fp.add("number"))
                .build();
        List<Attachment> attachments = dataManager.load(Attachment.class)
                .query("select a from Attachment a where a.contract is not null order by a.id")
                .fetchPlan(attachmentOwnersPlan)
                .list();
        rows.addAll(attachments.stream()
                .filter(a -> matchesAttachmentFile(a, lowerQ))
                .limit(50)
                .map(a -> new SearchRow(messages.getMessage(getClass(), "globalSearch.type.attachment"),
                        contractNameForAttachment(a), a.getFileName(), "attachments/" + a.getId()))
                .toList());

        hintLabel.setText(messages.formatMessage(getClass(), "globalSearch.foundCount", rows.size()));
        resultsDc.getMutableItems().clear();
        for (SearchRow r : rows) {
            KeyValueEntity e = new KeyValueEntity();
            e.setValue("type", r.type());
            e.setValue("relatedName", r.relatedName());
            e.setValue("title", r.title());
            e.setValue("route", r.route());
            resultsDc.getMutableItems().add(e);
        }
    }

    private String contractNameForAttachment(Attachment a) {
        return a.getContract() != null ? a.getContract().getInstanceName() : "";
    }

    private boolean matchesAttachmentFile(Attachment attachment, String lowerQ) {
        String fileName = attachment.getFileName();
        if (fileName != null && fileName.toLowerCase(Locale.ROOT).contains(lowerQ)) {
            return true;
        }
        if (attachment.getFile() == null) {
            return false;
        }
        String ext = extension(fileName);
        // Plain-text content; binary formats can be added later (e.g. PDF/DOCX parsers).
        if (!isTextExtension(ext)) {
            return false;
        }
        FileStorage fileStorage = resolveFileStorage(attachment.getFile());
        try (var in = fileStorage.openStream(attachment.getFile())) {
            byte[] bytes = in.readNBytes(MAX_ATTACHMENT_CONTENT_BYTES);
            return textBytesContain(bytes, lowerQ);
        } catch (Exception ignored) {
            return false;
        }
    }

    private FileStorage resolveFileStorage(io.jmix.core.FileRef ref) {
        String storageName = ref.getStorageName();
        if (storageName != null && !storageName.isBlank()) {
            try {
                return fileStorageLocator.getByName(storageName);
            } catch (Exception ignored) {
                return fileStorageLocator.getDefault();
            }
        }
        return fileStorageLocator.getDefault();
    }

    private static String normalizeUtf8Text(String raw) {
        String s = raw;
        if (!s.isEmpty() && s.charAt(0) == '\uFEFF') {
            s = s.substring(1);
        }
        return s.toLowerCase(Locale.ROOT);
    }

    private static boolean textBytesContain(byte[] bytes, String lowerQ) {
        if (bytes.length == 0) {
            return false;
        }
        String asUtf8 = normalizeUtf8Text(new String(bytes, StandardCharsets.UTF_8));
        if (asUtf8.contains(lowerQ)) {
            return true;
        }
        try {
            String asCp1251 = normalizeUtf8Text(new String(bytes, WINDOWS_1251));
            return asCp1251.contains(lowerQ);
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isTextExtension(String ext) {
        return "txt".equals(ext)
                || "csv".equals(ext)
                || "json".equals(ext)
                || "xml".equals(ext)
                || "md".equals(ext)
                || "log".equals(ext);
    }

    private String extension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public record SearchRow(String type, String relatedName, String title, String route) {
    }
}

