package com.accountingsystem.pricetag.service;

import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.common.pdf.PdfFontHelper;
import com.accountingsystem.pricetag.ITagPrinterDriver;
import com.accountingsystem.pricetag.domain.PriceTag;
import com.accountingsystem.pricetag.domain.TagSize;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * TagPrintingDriver implementation rendering standard and small tobacco price tags to PDF via OpenPDF.
 */
@Slf4j
@Component
public class TagPrinter implements ITagPrinterDriver {

    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final PriceTagCreator priceTagCreator;
    private final Path printsDir;

    public TagPrinter(PriceTagCreator priceTagCreator,
                      @Value("${accounting.prints-dir:./output/prints}") String printsDir) {
        this.priceTagCreator = priceTagCreator;
        this.printsDir = Path.of(printsDir).toAbsolutePath().normalize();
    }

    @Override
    public void printPriceTag(List<Product> productList) {
        if (productList == null || productList.isEmpty()) {
            return;
        }
        List<PriceTag> tags = priceTagCreator.createPriceTagList(productList);
        printPriceTags(tags, "batch");
    }

    @Override
    public String printPriceTags(List<PriceTag> tags, String jobName) {
        if (tags == null || tags.isEmpty()) {
            throw new IllegalArgumentException("Немає цінників для друку");
        }
        ensurePrintsDir();
        String safeJob = (jobName == null || jobName.isBlank()) ? "tags" : jobName.replaceAll("[^a-zA-Z0-9_-]", "_");
        String fileName = "pricetag_" + safeJob + "_" + LocalDateTime.now().format(FILE_TS) + ".pdf";
        Path target = printsDir.resolve(fileName);

        boolean allSmall = tags.stream().allMatch(t -> t.getTagSize() == TagSize.SMALL_TOBACCO);
        int columns = allSmall ? 3 : 2;

        Document document = new Document(PageSize.A4, 24f, 24f, 24f, 24f);
        try (OutputStream out = Files.newOutputStream(target)) {
            PdfWriter writer = PdfWriter.getInstance(document, out);
            document.open();

            Font headerFont = PdfFontHelper.boldFont(12f);
            Paragraph header = new Paragraph("Цінники (" + (allSmall ? "SMALL_TOBACCO" : "STANDARD") + ")", headerFont);
            header.setSpacingAfter(10f);
            document.add(header);

            PdfPTable grid = new PdfPTable(columns);
            grid.setWidthPercentage(100);
            PdfContentByte cb = writer.getDirectContent();

            for (PriceTag tag : tags) {
                grid.addCell(buildTagCell(tag, cb));
            }
            int remainder = tags.size() % columns;
            if (remainder != 0) {
                for (int i = 0; i < columns - remainder; i++) {
                    PdfPCell empty = new PdfPCell();
                    empty.setBorder(Rectangle.NO_BORDER);
                    grid.addCell(empty);
                }
            }

            document.add(grid);
            document.close();
            log.info("Price tags PDF generated ({} tags): {}", tags.size(), target);
            return fileName;
        } catch (Exception ex) {
            throw new IllegalStateException("Помилка генерації PDF цінників", ex);
        }
    }

    private PdfPCell buildTagCell(PriceTag tag, PdfContentByte cb) {
        boolean small = tag.getTagSize() == TagSize.SMALL_TOBACCO;
        Font nameFont = PdfFontHelper.boldFont(small ? 8.5f : 11f);
        Font priceFont = PdfFontHelper.boldFont(small ? 14f : 18f);
        Font metaFont = PdfFontHelper.regularFont(small ? 7f : 8f);

        PdfPCell cell = new PdfPCell();
        cell.setPadding(small ? 6f : 10f);
        cell.setBorderWidth(1f);

        if (tag.isMorningReprint()) {
            Paragraph morning = new Paragraph("РАНКОВЕ ОНОВЛЕННЯ", metaFont);
            morning.setAlignment(Element.ALIGN_RIGHT);
            cell.addElement(morning);
        }

        Paragraph name = new Paragraph(tag.getName(), nameFont);
        name.setSpacingAfter(4f);
        cell.addElement(name);

        Paragraph price = new Paragraph(String.format("%.2f грн", tag.getPrice()), priceFont);
        price.setAlignment(Element.ALIGN_RIGHT);
        price.setSpacingAfter(4f);
        cell.addElement(price);

        Barcode128 barcode = new Barcode128();
        barcode.setCode(tag.getBarcode());
        barcode.setBarHeight(small ? 16f : 22f);
        Image img = barcode.createImageWithBarcode(cb, null, null);
        img.setAlignment(Element.ALIGN_LEFT);
        cell.addElement(img);

        String dateStr = tag.getCreatingDate() != null ? tag.getCreatingDate().format(DATE_FMT) : "";
        Paragraph meta = new Paragraph(tag.getTagSize() + "  |  " + dateStr, metaFont);
        meta.setSpacingBefore(3f);
        cell.addElement(meta);
        return cell;
    }

    private void ensurePrintsDir() {
        try {
            Files.createDirectories(printsDir);
        } catch (IOException ex) {
            throw new IllegalStateException("Не вдалося створити каталог друку: " + printsDir, ex);
        }
    }
}
