package com.accountingsystem.warehouse.service;

import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.UnitOfMeasure;
import com.accountingsystem.common.pdf.PdfFontHelper;
import com.accountingsystem.warehouse.domain.InventoryAct;
import com.accountingsystem.warehouse.domain.StockItem;
import com.accountingsystem.warehouse.domain.StockTransfer;
import com.accountingsystem.warehouse.domain.Supplier;
import com.accountingsystem.warehouse.domain.SupplyOrder;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.Hibernate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Generates A4 printable PDF forms (OpenPDF) for InventoryAct recount sheets,
 * SupplyOrder invoices, and StockTransfer waybills.
 */
@Slf4j
@Component
public class WarehouseDocumentPdfExporter {

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final DateTimeFormatter D_FMT = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final float[] TABLE_WEIGHTS = {0.6f, 3.6f, 1.2f, 1.2f, 0.8f, 1.3f, 1.5f};
    private static final Color HEADER_BG = new Color(235, 240, 245);

    private final Path printsDir;

    public WarehouseDocumentPdfExporter(@Value("${accounting.prints-dir:./output/prints}") String printsDir) {
        this.printsDir = Path.of(printsDir).toAbsolutePath().normalize();
    }

    public byte[] exportInventoryActPdf(InventoryAct act, String storeName) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 32f, 32f, 32f, 32f);
        try {
            PdfWriter.getInstance(doc, baos);
            doc.open();

            Font titleFont = PdfFontHelper.boldFont(14f);
            Font bold = PdfFontHelper.boldFont(9.5f);
            Font regular = PdfFontHelper.regularFont(9.5f);

            Paragraph title = new Paragraph("ВІДОМІСТЬ ІНВЕНТАРИЗАЦІЇ № " + act.getId(), titleFont);
            title.setSpacingAfter(8f);
            doc.add(title);

            doc.add(new Paragraph("Дата документа: " + formatDt(act.getDateTime()), regular));
            doc.add(new Paragraph("Організація: Мережа роздрібної торгівлі «AccountingSystem»", regular));
            doc.add(new Paragraph("Склад: " + storeName + "  |  Категорія: " + act.getCategory(), regular));
            doc.add(new Paragraph("Валюта: грн", regular));
            doc.add(spacer());

            PdfPTable table = createHeaderTable(bold);
            BigDecimal totalSum = BigDecimal.ZERO;
            int idx = 1;
            for (Map.Entry<Product, Float> entry : act.getExpectedItems().entrySet()) {
                Product p = (Product) Hibernate.unproxy(entry.getKey());
                float expected = entry.getValue() != null ? entry.getValue() : 0f;
                BigDecimal price = p.getPurchasePrice() != null ? p.getPurchasePrice() : BigDecimal.ZERO;
                BigDecimal lineSum = price.multiply(BigDecimal.valueOf(expected)).setScale(2, RoundingMode.HALF_UP);
                totalSum = totalSum.add(lineSum);

                addBodyCell(table, String.valueOf(idx++), regular, Element.ALIGN_CENTER);
                addBodyCell(table, p.getName() + " (" + p.getBarcode() + ")", regular, Element.ALIGN_LEFT);
                addBodyCell(table, formatQty(expected), regular, Element.ALIGN_RIGHT);
                // Blank column for manual shelf recount entry
                addBodyCell(table, " ", regular, Element.ALIGN_CENTER);
                addBodyCell(table, uomLabel(p), regular, Element.ALIGN_CENTER);
                addBodyCell(table, formatMoney(price), regular, Element.ALIGN_RIGHT);
                addBodyCell(table, formatMoney(lineSum), regular, Element.ALIGN_RIGHT);
            }
            addTotalRow(table, totalSum, bold);
            doc.add(table);

            doc.add(spacer());
            Paragraph totalLine = new Paragraph("Разом за відомістю: " + formatMoney(totalSum) + " грн", bold);
            totalLine.setAlignment(Element.ALIGN_RIGHT);
            doc.add(totalLine);

            doc.add(spacer());
            String author = act.getAuthor() != null ? act.getAuthor().getName() : "";
            doc.add(new Paragraph("Відвантажив: ______________________   " + author, regular));
            doc.add(new Paragraph("Перевірив (комісія): ______________________", regular));

            doc.close();
            byte[] pdf = baos.toByteArray();
            archiveCopy("inventory_act_" + act.getId() + ".pdf", pdf);
            return pdf;
        } catch (Exception ex) {
            throw new IllegalStateException("Помилка формування PDF інвентаризації #" + act.getId(), ex);
        }
    }

    public byte[] exportSupplyOrderPdf(SupplyOrder order, String storeName) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 32f, 32f, 32f, 32f);
        try {
            PdfWriter.getInstance(doc, baos);
            doc.open();

            Font titleFont = PdfFontHelper.boldFont(14f);
            Font bold = PdfFontHelper.boldFont(9.5f);
            Font regular = PdfFontHelper.regularFont(9.5f);

            Paragraph title = new Paragraph("НАКЛАДНА НА ПОСТАВКУ ТОВАРІВ № " + order.getId(), titleFont);
            title.setSpacingAfter(8f);
            doc.add(title);

            Supplier s = order.getSupplier();
            String supplierInfo = s.getName()
                    + (s.getEdrpou() != null ? ", ЄДРПОУ " + s.getEdrpou() : "")
                    + ", тел. " + s.getPhone();
            doc.add(new Paragraph("Дата створення: " + formatDt(order.getDateTime())
                    + "  |  Очікувана дата поставки: "
                    + (order.getExpectedDeliveryDate() != null ? order.getExpectedDeliveryDate().format(D_FMT) : "-"), regular));
            doc.add(new Paragraph("Організація (Покупець): Мережа «AccountingSystem»", regular));
            doc.add(new Paragraph("Постачальник: " + supplierInfo, regular));
            doc.add(new Paragraph("Склад отримання: " + storeName + "  |  Статус: " + order.getTransferStatus() + "  |  Валюта: грн", regular));
            doc.add(spacer());

            PdfPTable table = createHeaderTable(bold);
            BigDecimal totalSum = BigDecimal.ZERO;
            int idx = 1;
            for (StockItem item : order.getOrderedItems()) {
                Product p = (Product) Hibernate.unproxy(item.getProduct());
                BigDecimal price = p.getPurchasePrice() != null ? p.getPurchasePrice() : BigDecimal.ZERO;
                BigDecimal lineSum = price.multiply(BigDecimal.valueOf(item.getQuantity())).setScale(2, RoundingMode.HALF_UP);
                totalSum = totalSum.add(lineSum);

                addBodyCell(table, String.valueOf(idx++), regular, Element.ALIGN_CENTER);
                addBodyCell(table, p.getName() + " (" + p.getBarcode() + ")", regular, Element.ALIGN_LEFT);
                addBodyCell(table, "1", regular, Element.ALIGN_CENTER);
                addBodyCell(table, formatQty(item.getQuantity()), regular, Element.ALIGN_RIGHT);
                addBodyCell(table, uomLabel(p), regular, Element.ALIGN_CENTER);
                addBodyCell(table, formatMoney(price), regular, Element.ALIGN_RIGHT);
                addBodyCell(table, formatMoney(lineSum), regular, Element.ALIGN_RIGHT);
            }
            addTotalRow(table, totalSum, bold);
            doc.add(table);

            doc.add(spacer());
            Paragraph totalLine = new Paragraph("Разом до сплати: " + formatMoney(totalSum) + " грн", bold);
            totalLine.setAlignment(Element.ALIGN_RIGHT);
            doc.add(totalLine);

            doc.add(spacer());
            String author = order.getAuthor() != null ? order.getAuthor().getName() : "";
            doc.add(new Paragraph("Відвантажив: ______________________   (" + s.getName() + ")", regular));
            doc.add(new Paragraph("Прийняв: ______________________   " + author, regular));

            doc.close();
            byte[] pdf = baos.toByteArray();
            archiveCopy("supply_order_" + order.getId() + ".pdf", pdf);
            return pdf;
        } catch (Exception ex) {
            throw new IllegalStateException("Помилка формування PDF поставки #" + order.getId(), ex);
        }
    }

    public byte[] exportStockTransferPdf(StockTransfer transfer, String sourceStoreName, String targetStoreName) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 32f, 32f, 32f, 32f);
        try {
            PdfWriter.getInstance(doc, baos);
            doc.open();

            Font titleFont = PdfFontHelper.boldFont(14f);
            Font bold = PdfFontHelper.boldFont(9.5f);
            Font regular = PdfFontHelper.regularFont(9.5f);

            Paragraph title = new Paragraph("ВИДАТКОВА НАКЛАДНА НА ПЕРЕМІЩЕННЯ № " + transfer.getId(), titleFont);
            title.setSpacingAfter(8f);
            doc.add(title);

            doc.add(new Paragraph("Дата документа: " + formatDt(transfer.getDateTime()), regular));
            doc.add(new Paragraph("Організація: Мережа роздрібної торгівлі «AccountingSystem»", regular));
            doc.add(new Paragraph("Склад-відправник: " + sourceStoreName + "  ->  Склад-отримувач: " + targetStoreName, regular));
            doc.add(new Paragraph("Статус: " + transfer.getTransferStatus() + "  |  Валюта: грн", regular));
            doc.add(spacer());

            PdfPTable table = createHeaderTable(bold);
            BigDecimal totalSum = BigDecimal.ZERO;
            int idx = 1;
            for (StockItem item : transfer.getSentItems()) {
                Product p = (Product) Hibernate.unproxy(item.getProduct());
                BigDecimal price = p.getPurchasePrice() != null ? p.getPurchasePrice() : BigDecimal.ZERO;
                BigDecimal lineSum = price.multiply(BigDecimal.valueOf(item.getQuantity())).setScale(2, RoundingMode.HALF_UP);
                totalSum = totalSum.add(lineSum);

                addBodyCell(table, String.valueOf(idx++), regular, Element.ALIGN_CENTER);
                addBodyCell(table, p.getName() + " (" + p.getBarcode() + ")", regular, Element.ALIGN_LEFT);
                addBodyCell(table, "1", regular, Element.ALIGN_CENTER);
                addBodyCell(table, formatQty(item.getQuantity()), regular, Element.ALIGN_RIGHT);
                addBodyCell(table, uomLabel(p), regular, Element.ALIGN_CENTER);
                addBodyCell(table, formatMoney(price), regular, Element.ALIGN_RIGHT);
                addBodyCell(table, formatMoney(lineSum), regular, Element.ALIGN_RIGHT);
            }
            addTotalRow(table, totalSum, bold);
            doc.add(table);

            doc.add(spacer());
            Paragraph totalLine = new Paragraph("Разом за накладною: " + formatMoney(totalSum) + " грн", bold);
            totalLine.setAlignment(Element.ALIGN_RIGHT);
            doc.add(totalLine);

            doc.add(spacer());
            String author = transfer.getAuthor() != null ? transfer.getAuthor().getName() : "";
            doc.add(new Paragraph("Відвантажив: ______________________   " + author, regular));
            doc.add(new Paragraph("Отримав: ______________________", regular));

            doc.close();
            byte[] pdf = baos.toByteArray();
            archiveCopy("stock_transfer_" + transfer.getId() + ".pdf", pdf);
            return pdf;
        } catch (Exception ex) {
            throw new IllegalStateException("Помилка формування PDF переміщення #" + transfer.getId(), ex);
        }
    }

    private PdfPTable createHeaderTable(Font bold) {
        PdfPTable table = new PdfPTable(TABLE_WEIGHTS);
        table.setWidthPercentage(100f);
        for (String col : new String[]{"№", "Товар", "К-сть в бл", "Кіл-ть", "Од.", "Ціна", "Сума"}) {
            PdfPCell cell = new PdfPCell(new Phrase(col, bold));
            cell.setBackgroundColor(HEADER_BG);
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setPadding(5f);
            table.addCell(cell);
        }
        table.setHeaderRows(1);
        return table;
    }

    private static void addBodyCell(PdfPTable table, String text, Font font, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(align);
        cell.setPadding(5f);
        table.addCell(cell);
    }

    private static void addTotalRow(PdfPTable table, BigDecimal totalSum, Font bold) {
        PdfPCell labelCell = new PdfPCell(new Phrase("Разом", bold));
        labelCell.setColspan(6);
        labelCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        labelCell.setPadding(5f);
        labelCell.setBackgroundColor(HEADER_BG);
        table.addCell(labelCell);

        PdfPCell sumCell = new PdfPCell(new Phrase(formatMoney(totalSum), bold));
        sumCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        sumCell.setPadding(5f);
        sumCell.setBackgroundColor(HEADER_BG);
        table.addCell(sumCell);
    }

    private void archiveCopy(String fileName, byte[] content) {
        try {
            Files.createDirectories(printsDir);
            Files.write(printsDir.resolve(fileName), content);
        } catch (IOException ex) {
            log.warn("Could not save PDF copy {}: {}", fileName, ex.getMessage());
        }
    }

    private static Paragraph spacer() {
        Paragraph p = new Paragraph(" ");
        p.setSpacingAfter(4f);
        return p;
    }

    private static String uomLabel(Product p) {
        UnitOfMeasure uom = p.getUnitOfMeasure() != null ? p.getUnitOfMeasure() : UnitOfMeasure.PCS;
        return uom.getLabel();
    }

    private static String formatDt(LocalDateTime dt) {
        return dt == null ? "-" : dt.format(DT_FMT);
    }

    private static String formatMoney(BigDecimal val) {
        return val == null ? "0.00" : String.format("%.2f", val);
    }

    private static String formatQty(float qty) {
        return qty == (long) qty ? String.format("%d", (long) qty) : String.format("%.3f", qty);
    }
}
