package com.easydocs.service;

import com.easydocs.model.dto.FieldMetaDto;
import com.easydocs.model.dto.ValidationRuleDto;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.xwpf.usermodel.*;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses a .docx template and extracts all {{field:type|options}} variables
 * into FieldMetaDto objects, preserving the rawTag for later rendering.
 */
@Service
@Slf4j
public class TemplateParserService {

    // Matches {{anything}} — poi-tl will handle split runs during rendering,
    // but for parsing we work with paragraph-merged text.
    private static final Pattern TAG_RE = Pattern.compile("\\{\\{([^}]+)}}");

    public List<FieldMetaDto> parse(byte[] docxBytes) {
        List<FieldMetaDto> fields = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();

        try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(docxBytes))) {
            List<String> texts = collectAllParagraphTexts(doc);
            for (String text : texts) {
                extractFields(text, fields, seen);
            }
        } catch (Exception e) {
            log.error("Failed to parse template", e);
            throw new RuntimeException("Failed to parse template: " + e.getMessage());
        }
        return fields;
    }

    // ─── Private helpers ────────────────────────────────────────────────────

    private List<String> collectAllParagraphTexts(XWPFDocument doc) {
        List<String> texts = new ArrayList<>();

        // Body paragraphs
        for (XWPFParagraph p : doc.getParagraphs()) texts.add(mergeRuns(p));

        // Tables
        for (XWPFTable table : doc.getTables()) {
            for (XWPFTableRow row : table.getRows()) {
                for (XWPFTableCell cell : row.getTableCells()) {
                    for (XWPFParagraph p : cell.getParagraphs()) texts.add(mergeRuns(p));
                }
            }
        }

        // Headers and footers
        doc.getHeaderList().forEach(h -> h.getParagraphs().forEach(p -> texts.add(mergeRuns(p))));
        doc.getFooterList().forEach(f -> f.getParagraphs().forEach(p -> texts.add(mergeRuns(p))));

        return texts;
    }

    /** Merge all run texts of a paragraph into one string (handles split tags). */
    private String mergeRuns(XWPFParagraph paragraph) {
        StringBuilder sb = new StringBuilder();
        for (XWPFRun run : paragraph.getRuns()) {
            String t = run.getText(0);
            if (t != null) sb.append(t);
        }
        return sb.toString();
    }

    private void extractFields(String text, List<FieldMetaDto> fields, Set<String> seen) {
        Matcher m = TAG_RE.matcher(text);
        while (m.find()) {
            String raw = m.group(1).trim();

            // Skip loop/condition block tags
            if (raw.startsWith("#") || raw.startsWith("/") || raw.startsWith("@")) continue;

            String[] parts = raw.split("\\|");
            String namePart = parts[0].trim();
            String[] nameType = namePart.split(":");
            String name = nameType[0].trim();

            if (name.isEmpty() || seen.contains(name)) continue;
            seen.add(name);

            String typeStr = nameType.length > 1 ? nameType[1].trim().toLowerCase() : "text";
            String resolvedType = resolveType(typeStr);

            FieldMetaDto.FieldMetaDtoBuilder builder = FieldMetaDto.builder()
                    .id(UUID.randomUUID().toString())
                    .name(name)
                    .type(resolvedType)
                    .label(name)
                    .required(false)
                    .rawTag(raw);

            List<ValidationRuleDto> validations = new ArrayList<>();

            for (int i = 1; i < parts.length; i++) {
                String part = parts[i].trim();
                if (part.equals("required")) {
                    builder.required(true);
                } else if (part.startsWith("label:")) {
                    builder.label(part.substring(6));
                } else if (part.startsWith("hint:")) {
                    builder.hint(part.substring(5));
                } else if (part.startsWith("placeholder:")) {
                    builder.placeholder(part.substring(12));
                } else if (part.startsWith("group:")) {
                    builder.group(part.substring(6));
                } else if (part.startsWith("if:")) {
                    builder.conditional(part.substring(3));
                } else if (typeStr.startsWith("select:")) {
                    // options already handled via typeStr
                } else {
                    // Try as validation rule: min:N, max:N, pattern:..., minDate:..., maxDate:...
                    String[] kv = part.split(":", 2);
                    if (kv.length == 2) {
                        String ruleType = kv[0].trim();
                        if (List.of("min", "max", "pattern", "minDate", "maxDate").contains(ruleType)) {
                            ValidationRuleDto rule = new ValidationRuleDto();
                            rule.setType(ruleType);
                            rule.setValue(kv[1].trim());
                            validations.add(rule);
                        }
                    }
                }
            }

            // Handle select options: select:opt1,opt2,opt3
            if (typeStr.startsWith("select:")) {
                String[] opts = typeStr.substring(7).split(",");
                builder.options(Arrays.stream(opts).map(String::trim).toList());
                builder.type("select");
            }

            if (!validations.isEmpty()) builder.validation(validations);

            fields.add(builder.build());
        }
    }

    private String resolveType(String typeStr) {
        if (typeStr.startsWith("select")) return "select";
        return switch (typeStr) {
            case "number"    -> "number";
            case "date"      -> "date";
            case "email"     -> "email";
            case "tel"       -> "tel";
            case "textarea"  -> "textarea";
            case "richtext"  -> "richtext";
            case "boolean"   -> "boolean";
            case "signature" -> "signature";
            default          -> "text";
        };
    }
}
