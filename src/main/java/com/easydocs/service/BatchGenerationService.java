package com.easydocs.service;

import com.easydocs.model.dto.FieldMetaDto;
import com.easydocs.model.entity.TemplateEntity;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.opencsv.CSVReader;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.*;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
@RequiredArgsConstructor
@Slf4j
public class BatchGenerationService {

    private final DocumentGenerationService generationService;
    private final TemplateStorageService storageService;
    private final ObjectMapper objectMapper;

    /** Batch from saved template (uses normalized file from DB). */
    public byte[] generateBatch(Long templateId, byte[] csvBytes) {
        TemplateEntity template = storageService.findEntityById(templateId);
        List<FieldMetaDto> fields = parseFields(template.getFieldsJson());
        byte[] zip = buildZip(template.getNormalizedFile(), fields, template.getName(), csvBytes);
        storageService.incrementUsage(templateId);
        return zip;
    }

    /** Batch from inline file upload (no DB required). */
    public byte[] generateBatchInline(
            byte[] normalizedDocxBytes,
            List<FieldMetaDto> fields,
            String templateName,
            byte[] csvBytes) {
        return buildZip(normalizedDocxBytes, fields, templateName, csvBytes);
    }

    // ─── Private helpers ─────────────────────────────────────────────────────

    private byte[] buildZip(
            byte[] normalizedDocx,
            List<FieldMetaDto> fields,
            String templateName,
            byte[] csvBytes) {

        List<Map<String, String>> rows = parseCsv(csvBytes);
        if (rows.isEmpty()) throw new RuntimeException("CSV file is empty");

        try (ByteArrayOutputStream zipOut = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(zipOut)) {

            for (int i = 0; i < rows.size(); i++) {
                byte[] docxBytes = generationService.generate(normalizedDocx, fields, rows.get(i));
                zip.putNextEntry(new ZipEntry(templateName + "_row" + (i + 1) + ".docx"));
                zip.write(docxBytes);
                zip.closeEntry();
            }

            zip.finish();
            return zipOut.toByteArray();

        } catch (IOException e) {
            throw new RuntimeException("Batch generation failed: " + e.getMessage());
        }
    }

    private List<Map<String, String>> parseCsv(byte[] csvBytes) {
        try (CSVReader reader = new CSVReader(
                new InputStreamReader(new ByteArrayInputStream(csvBytes)))) {

            List<String[]> all = reader.readAll();
            if (all.isEmpty()) return List.of();

            String[] headers = all.get(0);
            List<Map<String, String>> rows = new ArrayList<>();

            for (int i = 1; i < all.size(); i++) {
                String[] row = all.get(i);
                Map<String, String> map = new LinkedHashMap<>();
                for (int j = 0; j < headers.length && j < row.length; j++) {
                    map.put(headers[j].trim(), row[j].trim());
                }
                if (!map.isEmpty()) rows.add(map);
            }
            return rows;
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse CSV: " + e.getMessage());
        }
    }

    private List<FieldMetaDto> parseFields(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }
}
