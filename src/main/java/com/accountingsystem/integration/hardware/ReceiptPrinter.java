package com.accountingsystem.integration.hardware;

import com.accountingsystem.common.pdf.PdfFontHelper;
import com.accountingsystem.pos.domain.FiscalReport;
import com.accountingsystem.pos.domain.Receipt;
import com.accountingsystem.pos.domain.ReceiptItem;
import com.accountingsystem.pos.domain.ReceiptStatus;
import com.accountingsystem.pos.domain.ZReport;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.Barcode128;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Peripheral emulator for ReceiptPrinter generating thermal-width PDF receipts and X/Z reports via OpenPDF.
 */
@Slf4j
@Component
public class ReceiptPrinter {

    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter DISPLAY_TS = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");
    private static final Rectangle THERMAL_PAGE = new Rectangle(226f, 620f);

    private final Path printsDir;

    public ReceiptPrinter(@Value("${accounting.prints-dir:./output/prints}") String printsDir) {
        this.printsDir = Path.of(printsDir).toAbsolutePath().normalize();
    }

    public String printReceipt(Receipt receipt) {
        ensurePrintsDir();
        String fileName = "receipt_" + receipt.getId() + "_" + LocalDateTime.now().format(FILE_TS) + ".pdf";
        Path target = printsDir.resolve(fileName);

        Document document = new Document(THERMAL_PAGE, 12f, 12f, 14f, 14f);
        try (OutputStream out = Files.newOutputStream(target)) {
            PdfWriter writer = PdfWriter.getInstance(document, out);
            document.open();

            Font titleFont = PdfFontHelper.boldFont(11f);
            Font bold = PdfFontHelper.boldFont(8.5f);
            Font regular = PdfFontHelper.regularFont(8f);
            Font small = PdfFontHelper.regularFont(7f);

            boolean isReturn = receipt.getReceiptStatus() == ReceiptStatus.RETURNED;
            addCentered(document, "ACCOUNTING SYSTEM", titleFont);
            addCentered(document, isReturn ? "ФІСКАЛЬНИЙ ЧЕК ПОВЕРНЕННЯ" : "ФІСКАЛЬНИЙ КАСОВИЙ ЧЕК", bold);
            addCentered(document, "--------------------------------", regular);

            document.add(new Paragraph("Чек №: " + receipt.getId(), regular));
            document.add(new Paragraph("Дата: " + formatTs(receipt.getCreatingTime()), regular));
            document.add(new Paragraph("Статус: " + receipt.getReceiptStatus(), regular));
            if (receipt.getFiscalNumber() != null) {
                document.add(new Paragraph("ФН ПРРО: " + receipt.getFiscalNumber(), regular));
            }
            if (receipt.getEmployee() != null) {
                document.add(new Paragraph("Працівник: " + receipt.getEmployee().getName(), regular));
            }
            if (receipt.getClient() != null) {
                document.add(new Paragraph("Карта лояльності: " + receipt.getClient().getLoyaltyCardBarcode(), regular));
            }
            document.add(new Paragraph(" ", small));

            PdfPTable table = new PdfPTable(new float[]{2.4f, 0.9f, 1.1f});
            table.setWidthPercentage(100);
            addCell(table, "Товар", bold, Element.ALIGN_LEFT);
            addCell(table, "Кіл-ть", bold, Element.ALIGN_RIGHT);
            addCell(table, "Сума", bold, Element.ALIGN_RIGHT);

            for (ReceiptItem item : receipt.getProductList()) {
                String name = item.getProduct() != null ? item.getProduct().getName() : "Позиція";
                if (item.getItemOptions() != null && !item.getItemOptions().isBlank()) {
                    name = name + " (" + item.getItemOptions() + ")";
                }
                if (item.getExciseStamp() != null && !item.getExciseStamp().isBlank()) {
                    name = name + "\nАкцизна марка: " + item.getExciseStamp();
                }
                addCell(table, name, regular, Element.ALIGN_LEFT);
                addCell(table, formatQty(item.getQuantity()), regular, Element.ALIGN_RIGHT);
                addCell(table, formatMoney(item.getSubtotal()), regular, Element.ALIGN_RIGHT);
            }
            document.add(table);

            document.add(new Paragraph("--------------------------------", regular));
            if (receipt.getDiscountAmount() != null && receipt.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
                document.add(new Paragraph("Знижка лояльності: -" + formatMoney(receipt.getDiscountAmount()) + " грн", regular));
            }
            document.add(new Paragraph((isReturn ? "ПОВЕРНЕНО ПОКУПЦЮ: " : "ДО СПЛАТИ: ")
                    + formatMoney(receipt.getTotalPrice()) + " грн", titleFont));
            if (receipt.getPaymentType() != null) {
                document.add(new Paragraph("Оплата: " + receipt.getPaymentType(), regular));
            }
            if (receipt.getPaidAmount() != null) {
                document.add(new Paragraph("Внесено: " + formatMoney(receipt.getPaidAmount()) + " грн", regular));
            }
            if (receipt.getChangeAmount() != null) {
                document.add(new Paragraph("Решта: " + formatMoney(receipt.getChangeAmount()) + " грн", regular));
            }

            document.add(new Paragraph(" ", small));
            PdfContentByte cb = writer.getDirectContent();
            Barcode128 barcode = new Barcode128();
            barcode.setCode("RCPT-" + receipt.getId());
            barcode.setBarHeight(24f);
            Image barcodeImg = barcode.createImageWithBarcode(cb, null, null);
            barcodeImg.setAlignment(Element.ALIGN_CENTER);
            document.add(barcodeImg);

            addCentered(document, "Дякуємо за покупку!", bold);
            document.close();
            log.info("Receipt PDF generated: {}", target);
            return fileName;
        } catch (Exception ex) {
            throw new IllegalStateException("Помилка генерації PDF чека #" + receipt.getId(), ex);
        }
    }

    public String printFiscalReport(FiscalReport report) {
        ensurePrintsDir();
        boolean isZ = report instanceof ZReport;
        String prefix = isZ ? "z_report_" : "x_report_";
        String fileName = prefix + report.getId() + "_" + LocalDateTime.now().format(FILE_TS) + ".pdf";
        Path target = printsDir.resolve(fileName);

        Document document = new Document(THERMAL_PAGE, 12f, 12f, 14f, 14f);
        try (OutputStream out = Files.newOutputStream(target)) {
            PdfWriter.getInstance(document, out);
            document.open();

            Font titleFont = PdfFontHelper.boldFont(11f);
            Font bold = PdfFontHelper.boldFont(8.5f);
            Font regular = PdfFontHelper.regularFont(8.5f);

            addCentered(document, "ACCOUNTING SYSTEM", titleFont);
            addCentered(document, isZ ? "ФІСКАЛЬНИЙ Z-ЗВІТ" : "ПРОМІЖНИЙ X-ЗВІТ", bold);
            addCentered(document, "--------------------------------", regular);

            document.add(new Paragraph("Звіт №: " + report.getId(), regular));
            document.add(new Paragraph("Час друку: " + formatTs(report.getPrintDateTime()), regular));
            if (report.getShift() != null) {
                document.add(new Paragraph("Зміна №: " + report.getShift().getId(), regular));
            }
            document.add(new Paragraph("--------------------------------", regular));
            document.add(new Paragraph("Загальний оборот: " + formatMoney(report.getTotalSales()) + " грн", bold));
            document.add(new Paragraph("Готівка: " + formatMoney(report.getCashTotal()) + " грн", regular));
            document.add(new Paragraph("Банківська картка: " + formatMoney(report.getCardTotal()) + " грн", regular));
            document.add(new Paragraph("Повернення/анулювання: " + formatMoney(report.getReturnsTotal()) + " грн", regular));
            document.add(new Paragraph("ПДВ (20%): " + formatMoney(report.getTaxTotal()) + " грн", regular));
            document.add(new Paragraph("--------------------------------", regular));
            addCentered(document, isZ ? "ЛІЧИЛЬНИКИ КАСИ ОБНУЛЕНО" : "БЕЗ ОБНУЛЕННЯ ЛІЧИЛЬНИКІВ", bold);
            document.close();
            log.info("Fiscal report PDF generated: {}", target);
            return fileName;
        } catch (Exception ex) {
            throw new IllegalStateException("Помилка генерації PDF звіту #" + report.getId(), ex);
        }
    }

    public List<String> listGeneratedFiles() {
        if (!Files.exists(printsDir)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(printsDir)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase().endsWith(".pdf"))
                    .sorted(Comparator.comparingLong((Path p) -> p.toFile().lastModified()).reversed())
                    .map(path -> path.getFileName().toString())
                    .toList();
        } catch (IOException ex) {
            throw new IllegalStateException("Не вдалося прочитати каталог друку", ex);
        }
    }

    public Path resolveFile(String fileName) {
        if (fileName == null || fileName.isBlank() || fileName.contains("..")
                || fileName.contains("/") || fileName.contains("\\")) {
            throw new IllegalArgumentException("Некоректне ім'я файлу: " + fileName);
        }
        Path resolved = printsDir.resolve(fileName).normalize();
        if (!resolved.startsWith(printsDir)) {
            throw new IllegalArgumentException("Доступ до файлу заборонено");
        }
        return resolved;
    }

    private void ensurePrintsDir() {
        try {
            Files.createDirectories(printsDir);
        } catch (IOException ex) {
            throw new IllegalStateException("Не вдалося створити каталог друку: " + printsDir, ex);
        }
    }

    private static void addCentered(Document doc, String text, Font font) {
        Paragraph p = new Paragraph(text, font);
        p.setAlignment(Element.ALIGN_CENTER);
        doc.add(p);
    }

    private static void addCell(PdfPTable table, String text, Font font, int align) {
        PdfPCell cell = new PdfPCell(new Paragraph(text, font));
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setHorizontalAlignment(align);
        cell.setPaddingBottom(2f);
        table.addCell(cell);
    }

    private static String formatTs(LocalDateTime dt) {
        return dt == null ? "-" : dt.format(DISPLAY_TS);
    }

    private static String formatMoney(BigDecimal val) {
        return val == null ? "0.00" : String.format("%.2f", val);
    }

    private static String formatQty(float qty) {
        return qty == (long) qty ? String.format("%d", (long) qty) : String.format("%.3f", qty);
    }
}
