package com.eurochem.testtask.service;

import com.eurochem.testtask.entity.Contract;
import com.eurochem.testtask.entity.Invoice;
import com.eurochem.testtask.entity.ServiceCompletionCertificate;
import com.lowagie.text.Document;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class DocumentExportService {

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public byte[] contractXlsx(Contract c) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XSSFSheet sheet = wb.createSheet("Contract");
            int r = 0;
            r = kv(sheet, r, "Number", c.getNumber());
            r = kv(sheet, r, "Status", c.getStatus() != null ? c.getStatus().getName() : null);
            r = kv(sheet, r, "Customer", c.getCustomer() != null ? c.getCustomer().getName() : null);
            r = kv(sheet, r, "Performer", c.getPerformer() != null ? c.getPerformer().getName() : null);
            r = kv(sheet, r, "Date from", fmt(c.getDateFrom()));
            r = kv(sheet, r, "Date to", fmt(c.getDateTo()));
            r = kv(sheet, r, "VAT %", bd(c.getVat()));
            r = kv(sheet, r, "Amount", bd(c.getAmount()));
            r = kv(sheet, r, "Total amount", bd(c.getTotalAmount()));

            sheet.autoSizeColumn(0);
            sheet.autoSizeColumn(1);
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to generate XLSX", e);
        }
    }

    public byte[] contractsXlsx(List<Contract> contracts, LocalDateTime from, LocalDateTime to) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XSSFSheet sheet = wb.createSheet("Contracts");
            int r = 0;
            Row title = sheet.createRow(r++);
            title.createCell(0).setCellValue("Contracts by period");
            title.createCell(1).setCellValue(fmt(from) + " .. " + fmt(to));

            Row header = sheet.createRow(r++);
            header.createCell(0).setCellValue("Number");
            header.createCell(1).setCellValue("Status");
            header.createCell(2).setCellValue("Customer");
            header.createCell(3).setCellValue("Performer");
            header.createCell(4).setCellValue("Date from");
            header.createCell(5).setCellValue("Date to");
            header.createCell(6).setCellValue("Amount");
            header.createCell(7).setCellValue("VAT %");
            header.createCell(8).setCellValue("Total amount");

            for (Contract c : contracts) {
                Row row = sheet.createRow(r++);
                row.createCell(0).setCellValue(safe(c.getNumber()));
                row.createCell(1).setCellValue(c.getStatus() != null ? safe(c.getStatus().getName()) : "");
                row.createCell(2).setCellValue(c.getCustomer() != null ? safe(c.getCustomer().getName()) : "");
                row.createCell(3).setCellValue(c.getPerformer() != null ? safe(c.getPerformer().getName()) : "");
                row.createCell(4).setCellValue(fmt(c.getDateFrom()));
                row.createCell(5).setCellValue(fmt(c.getDateTo()));
                row.createCell(6).setCellValue(bd(c.getAmount()));
                row.createCell(7).setCellValue(bd(c.getVat()));
                row.createCell(8).setCellValue(bd(c.getTotalAmount()));
            }

            for (int i = 0; i <= 8; i++) {
                sheet.autoSizeColumn(i);
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to generate period XLSX", e);
        }
    }

    public byte[] invoiceDocx(Invoice i) {
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            title(doc, "Invoice");
            p(doc, "Invoice number: " + safe(i.getNumber()));
            p(doc, "Status: " + (i.getStatus() != null ? i.getStatus().getId() : ""));
            if (i.getStage() != null) {
                p(doc, "Stage: " + i.getStage().getInstanceName());
            }
            p(doc, "Date: " + fmt(i.getDate()));
            p(doc, "VAT %: " + bd(i.getVat()));
            p(doc, "Amount: " + bd(i.getAmount()));
            p(doc, "Total amount: " + bd(i.getTotalAmount()));
            p(doc, "Description: " + safe(i.getDescription()));

            doc.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to generate DOCX", e);
        }
    }

    public byte[] certificatePdf(ServiceCompletionCertificate c) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document();
            PdfWriter.getInstance(doc, out);
            doc.open();
            doc.add(new Paragraph("Service completion certificate"));
            doc.add(new Paragraph("Certificate number: " + safe(c.getNumber())));
            doc.add(new Paragraph("Status: " + (c.getStatus() != null ? c.getStatus().getName() : "")));
            doc.add(new Paragraph("Date: " + fmt(c.getDate())));
            if (c.getStage() != null) {
                doc.add(new Paragraph("Stage: " + c.getStage().getInstanceName()));
            }
            doc.add(new Paragraph("VAT %: " + bd(c.getVat())));
            doc.add(new Paragraph("Amount: " + bd(c.getAmount())));
            doc.add(new Paragraph("Total amount: " + bd(c.getTotalAmount())));
            doc.add(new Paragraph("Description: " + safe(c.getDescription())));
            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate PDF", e);
        }
    }

    private static int kv(XSSFSheet sheet, int r, String k, String v) {
        Row row = sheet.createRow(r++);
        Cell c0 = row.createCell(0);
        c0.setCellValue(k);
        Cell c1 = row.createCell(1);
        c1.setCellValue(v != null ? v : "");
        return r;
    }

    private static void title(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        XWPFRun run = p.createRun();
        run.setBold(true);
        run.setFontSize(16);
        run.setText(text);
    }

    private static void p(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        p.createRun().setText(text);
    }

    private static String fmt(java.time.LocalDateTime dt) {
        return dt != null ? DT.format(dt) : "";
    }

    private static String bd(BigDecimal v) {
        return v != null ? v.toPlainString() : "";
    }

    private static String safe(Object v) {
        return v != null ? String.valueOf(v) : "";
    }
}

