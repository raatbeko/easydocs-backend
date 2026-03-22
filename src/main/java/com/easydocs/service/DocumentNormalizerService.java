package com.easydocs.service;

import lombok.extern.slf4j.Slf4j;
import org.apache.poi.xwpf.usermodel.*;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Normalizes a .docx template in-place using Apache POI:
 *   {{field:type|options}} → {{field}}
 *   {{field:signature|...}} → {{@field}}   (poi-tl image tag)
 *
 * Works at the paragraph level by merging all runs into one text string,
 * performing the substitution, then distributing the result back.
 * This reliably handles cases where Word splits {{...}} across multiple runs.
 */
@Service
@Slf4j
public class DocumentNormalizerService {

    private static final Pattern TAG_RE = Pattern.compile("\\{\\{([^}]+)}}");

    public byte[] normalize(byte[] docxBytes) {
        try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(docxBytes))) {
            processDocument(doc);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            log.error("Failed to normalize template", e);
            throw new RuntimeException("Failed to normalize template: " + e.getMessage());
        }
    }

    private void processDocument(XWPFDocument doc) {
        doc.getParagraphs().forEach(this::normalizeParagraph);
        doc.getTables().forEach(t -> t.getRows().forEach(r ->
                r.getTableCells().forEach(c -> c.getParagraphs().forEach(this::normalizeParagraph))));
        doc.getHeaderList().forEach(h -> h.getParagraphs().forEach(this::normalizeParagraph));
        doc.getFooterList().forEach(f -> f.getParagraphs().forEach(this::normalizeParagraph));
    }

    private void normalizeParagraph(XWPFParagraph paragraph) {
        List<XWPFRun> runs = paragraph.getRuns();
        if (runs.isEmpty()) return;

        // Merge all run texts
        StringBuilder sb = new StringBuilder();
        for (XWPFRun run : runs) {
            String t = run.getText(0);
            if (t != null) sb.append(t);
        }
        String merged = sb.toString();
        if (!merged.contains("{{")) return;

        // Normalize each tag
        Matcher m = TAG_RE.matcher(merged);
        StringBuffer normalized = new StringBuffer();
        while (m.find()) {
            String inner = m.group(1).trim();
            // Skip loop/condition blocks — leave unchanged
            if (inner.startsWith("#") || inner.startsWith("/")) {
                m.appendReplacement(normalized, Matcher.quoteReplacement(m.group(0)));
                continue;
            }
            String namePart = inner.split("\\|")[0].trim();
            String[] nameType = namePart.split(":");
            String fieldName = nameType[0].trim();
            String typeStr = nameType.length > 1 ? nameType[1].trim().toLowerCase() : "text";
            boolean isSignature = typeStr.equals("signature");
            String replacement = isSignature ? "{{@" + fieldName + "}}" : "{{" + fieldName + "}}";
            m.appendReplacement(normalized, Matcher.quoteReplacement(replacement));
        }
        m.appendTail(normalized);
        String result = normalized.toString();

        if (result.equals(merged)) return;

        // Write normalized text back: first run gets full text, rest cleared
        // Formatting of the first run is preserved; within-tag formatting was
        // going to be replaced anyway.
        runs.get(0).setText(result, 0);
        for (int i = 1; i < runs.size(); i++) {
            runs.get(i).setText("", 0);
        }
    }
}
