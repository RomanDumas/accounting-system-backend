package com.accountingsystem.integration;

import com.lowagie.text.Font;
import com.lowagie.text.pdf.BaseFont;
import lombok.extern.slf4j.Slf4j;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Loads Unicode-capable fonts (supporting Ukrainian Cyrillic) for OpenPDF generators.
 */
@Slf4j
public final class PdfFontHelper {

    private static final List<String> REGULAR_FONT_PATHS = List.of(
            "C:/Windows/Fonts/arial.ttf",
            "C:/Windows/Fonts/segoeui.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
    );

    private static final List<String> BOLD_FONT_PATHS = List.of(
            "C:/Windows/Fonts/arialbd.ttf",
            "C:/Windows/Fonts/segoeuib.ttf",
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
    );

    private PdfFontHelper() {
    }

    public static BaseFont loadRegularBaseFont() {
        return loadFromCandidates(REGULAR_FONT_PATHS, BaseFont.HELVETICA);
    }

    public static BaseFont loadBoldBaseFont() {
        return loadFromCandidates(BOLD_FONT_PATHS, BaseFont.HELVETICA_BOLD);
    }

    public static Font regularFont(float size) {
        return new Font(loadRegularBaseFont(), size, Font.NORMAL);
    }

    public static Font boldFont(float size) {
        return new Font(loadBoldBaseFont(), size, Font.BOLD);
    }

    private static BaseFont loadFromCandidates(List<String> candidates, String fallbackBuiltIn) {
        for (String candidate : candidates) {
            try {
                if (Files.exists(Path.of(candidate))) {
                    return BaseFont.createFont(candidate, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
                }
            } catch (Exception ex) {
                log.debug("Failed to load font {}: {}", candidate, ex.getMessage());
            }
        }
        try {
            return BaseFont.createFont(fallbackBuiltIn, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to initialize OpenPDF base font", ex);
        }
    }
}
