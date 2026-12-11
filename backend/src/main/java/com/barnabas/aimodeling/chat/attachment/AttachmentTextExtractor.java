package com.barnabas.aimodeling.chat.attachment;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.tika.exception.EncryptedDocumentException;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.metadata.TikaCoreProperties;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.sax.BodyContentHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import technology.tabula.ObjectExtractor;
import technology.tabula.Page;
import technology.tabula.RectangularTextContainer;
import technology.tabula.Table;
import technology.tabula.extractors.SpreadsheetExtractionAlgorithm;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.List;

@Component
public class AttachmentTextExtractor {

    private static final Logger log = LoggerFactory.getLogger(AttachmentTextExtractor.class);

    private final int maxChars;
    private final int maxPagesPerDoc;
    private final AutoDetectParser tikaParser = new AutoDetectParser();

    public AttachmentTextExtractor(
        @Value("${aimodeling.attachments.max-chars:200000}") int maxChars,
        @Value("${aimodeling.attachments.max-pages-per-doc:300}") int maxPagesPerDoc) {
        this.maxChars = maxChars;
        this.maxPagesPerDoc = maxPagesPerDoc;
    }

    public String extractToContext(List<NamedAttachment> attachments) {
        String text = extractText(attachments);
        return text.isEmpty() ? "" : AttachmentContextMarkers.HEADER + text;
    }

    public String extractText(List<NamedAttachment> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        for (NamedAttachment attachment : attachments) {
            if (attachment == null || attachment.content() == null || attachment.content().length == 0) {
                continue;
            }
            String name = (attachment.filename() == null || attachment.filename().isBlank())
                ? "attachment" : attachment.filename();

            sb.append(AttachmentContextMarkers.FILE_BEGIN_PREFIX).append(name)
                    .append(AttachmentContextMarkers.FILE_MARKER_SUFFIX).append("\n");
            try {
                appendContent(sb, name, attachment.contentType(), attachment.content());
            } catch (InvalidPasswordException | EncryptedDocumentException e) {
                log.warn("File '{}' is password-protected; cannot extract text", name);
                sb.append("[This file is password-protected and its contents could not be read.]\n");
            } catch (Exception e) {
                log.warn("Failed to read file '{}': {}", name, e.toString());
                sb.append("[This file could not be read (").append(e.getClass().getSimpleName()).append(").]\n");
            }
            sb.append(AttachmentContextMarkers.FILE_END_PREFIX).append(name)
                    .append(AttachmentContextMarkers.FILE_MARKER_SUFFIX).append("\n\n");

            if (sb.length() >= maxChars) {
                sb.append("[Remaining attached file content was omitted because it exceeded the size limit.]\n");
                break;
            }
        }

        return sb.toString();
    }

    private void appendContent(StringBuilder sb, String name, String contentType, byte[] bytes) throws Exception {
        if (isPdf(name, contentType)) {
            appendPdf(sb, bytes);
        } else {
            appendViaTika(sb, name, bytes);
        }
    }

    private boolean isPdf(String name, String contentType) {
        if (contentType != null && contentType.toLowerCase().contains("pdf")) {
            return true;
        }
        return name != null && name.toLowerCase().endsWith(".pdf");
    }

    private void appendViaTika(StringBuilder sb, String name, byte[] bytes) throws Exception {
        BodyContentHandler handler = new BodyContentHandler(-1);
        Metadata metadata = new Metadata();
        metadata.set(TikaCoreProperties.RESOURCE_NAME_KEY, name);
        ParseContext parseContext = new ParseContext();
        try (InputStream in = new ByteArrayInputStream(bytes)) {
            tikaParser.parse(in, handler, metadata, parseContext);
        }
        appendTikaMetadata(sb, metadata);

        String text = handler.toString();
        if (text == null || text.isBlank()) {
            sb.append("[No selectable text was found in \"").append(name)
                .append("\"; it may be a scanned image or a non-text format, so its textual content is " +
                        "unavailable.]\n");
            return;
        }
        text = text.strip();

        int remaining = maxChars - sb.length();
        if (remaining <= 0) {
            return;
        }
        if (text.length() > remaining) {
            sb.append(text, 0, remaining);
            sb.append("\n[File \"").append(name).append("\" was truncated because it exceeded the size limit.]\n");
        } else {
            sb.append(text).append('\n');
        }
    }

    private void appendTikaMetadata(StringBuilder sb, Metadata metadata) {
        StringBuilder info = new StringBuilder();
        String pages = metadata.get("xmpTPg:NPages");
        if (pages != null && !pages.isBlank()) {
            info.append(pages).append(" page(s)");
        }
        String title = metadata.get(TikaCoreProperties.TITLE);
        if (title != null && !title.isBlank()) {
            appendSeparator(info);
            info.append("title: ").append(title.strip());
        }
        String author = metadata.get(TikaCoreProperties.CREATOR);
        if (author != null && !author.isBlank()) {
            appendSeparator(info);
            info.append("author: ").append(author.strip());
        }
        if (info.length() > 0) {
            sb.append("Document info: ").append(info).append('\n');
        }
    }

    private void appendSeparator(StringBuilder info) {
        if (info.length() > 0) {
            info.append("; ");
        }
    }

    private void appendPdf(StringBuilder sb, byte[] bytes) throws Exception {
        try (PDDocument document = PDDocument.load(new ByteArrayInputStream(bytes))) {
            int pageCount = document.getNumberOfPages();
            appendPdfMetadata(sb, document, pageCount);

            int pagesToRead = Math.min(pageCount, maxPagesPerDoc);

            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            stripper.setAddMoreFormatting(true);

            ObjectExtractor objectExtractor = null;
            SpreadsheetExtractionAlgorithm tableAlgorithm = null;
            try {
                objectExtractor = new ObjectExtractor(document);
                tableAlgorithm = new SpreadsheetExtractionAlgorithm();
            } catch (Exception e) {
                log.debug("Table extraction unavailable: {}", e.toString());
            }

            boolean anyText = false;
            for (int pageNumber = 1; pageNumber <= pagesToRead; pageNumber++) {
                stripper.setStartPage(pageNumber);
                stripper.setEndPage(pageNumber);
                String pageText = stripper.getText(document).strip();

                sb.append("\n--- Page ").append(pageNumber).append(" of ").append(pageCount).append(" ---\n");
                if (pageText.isEmpty()) {
                    sb.append("[No extractable text on this page; it may be a scanned image.]\n");
                } else {
                    anyText = true;
                    sb.append(pageText).append('\n');
                }

                if (objectExtractor != null) {
                    appendTables(sb, objectExtractor, tableAlgorithm, pageNumber);
                }

                if (sb.length() >= maxChars) {
                    break;
                }
            }

            if (pagesToRead < pageCount) {
                sb.append("\n[Only the first ").append(pagesToRead).append(" of ").append(pageCount)
                    .append(" pages were read.]\n");
            }
            if (!anyText) {
                sb.append("\n[No selectable text was found in this PDF; it appears to be image-based or scanned, "
                    + "so its textual content is unavailable.]\n");
            }
        }
    }

    private void appendPdfMetadata(StringBuilder sb, PDDocument document, int pageCount) {
        sb.append("Document info: ").append(pageCount).append(pageCount == 1 ? " page" : " pages");
        try {
            PDDocumentInformation info = document.getDocumentInformation();
            if (info != null) {
                String title = info.getTitle();
                String author = info.getAuthor();
                if (title != null && !title.isBlank()) {
                    sb.append("; title: ").append(title.strip());
                }
                if (author != null && !author.isBlank()) {
                    sb.append("; author: ").append(author.strip());
                }
            }
        } catch (Exception e) {
            log.debug("Could not read PDF metadata: {}", e.toString());
        }
        sb.append('\n');
    }

    private void appendTables(StringBuilder sb, ObjectExtractor objectExtractor,
                              SpreadsheetExtractionAlgorithm tableAlgorithm, int pageNumber) {
        try {
            Page page = objectExtractor.extract(pageNumber);
            if (page == null || !tableAlgorithm.isTabular(page)) {
                return;
            }
            List<Table> tables = tableAlgorithm.extract(page);
            int tableIndex = 0;
            for (Table table : tables) {
                String markdown = toMarkdownTable(table);
                if (markdown.isEmpty()) {
                    continue;
                }
                tableIndex++;
                sb.append("\nTable ").append(tableIndex).append(" (reconstructed):\n").append(markdown);
            }
        } catch (Exception e) {
            log.debug("Table extraction failed on page {}: {}", pageNumber, e.toString());
        }
    }

    private String toMarkdownTable(Table table) {
        List<?> rows = table.getRows();
        if (rows == null || rows.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        boolean headerWritten = false;
        for (Object rowObj : rows) {
            List<?> cells = (List<?>) rowObj;
            if (cells.isEmpty()) {
                continue;
            }
            out.append('|');
            for (Object cellObj : cells) {
                String text = ((RectangularTextContainer) cellObj).getText();
                text = (text == null ? "" : text).replace('\n', ' ').replace('|', '/').strip();
                out.append(' ').append(text).append(" |");
            }
            out.append('\n');
            if (!headerWritten) {
                out.append('|');
                for (int c = 0; c < cells.size(); c++) {
                    out.append(" --- |");
                }
                out.append('\n');
                headerWritten = true;
            }
        }
        return out.toString();
    }

    public record NamedAttachment(String filename, String contentType, byte[] content) {}
}
