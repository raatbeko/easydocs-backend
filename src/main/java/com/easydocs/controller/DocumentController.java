package com.easydocs.controller;

import com.easydocs.model.dto.FieldMetaDto;
import com.easydocs.model.dto.GenerateRequest;
import com.easydocs.model.entity.TemplateEntity;
import com.easydocs.service.BatchGenerationService;
import com.easydocs.service.DocumentGenerationService;
import com.easydocs.service.DocumentNormalizerService;
import com.easydocs.service.TemplateStorageService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentGenerationService generationService;
    private final DocumentNormalizerService normalizerService;
    private final BatchGenerationService batchGenerationService;
    private final TemplateStorageService storageService;
    private final ObjectMapper objectMapper;

    // ─── Saved-template endpoints ────────────────────────────────────────────

    /**
     * POST /api/documents/generate
     * Fill a saved template by ID → download .docx
     */
    @PostMapping("/generate")
    public ResponseEntity<byte[]> generate(@Valid @RequestBody GenerateRequest request) throws Exception {
        TemplateEntity template = storageService.findEntityById(request.getTemplateId());
        List<FieldMetaDto> fields = objectMapper.readValue(
                template.getFieldsJson(), new TypeReference<>() {});

        byte[] docxBytes = generationService.generate(
                template.getNormalizedFile(), fields, request.getValues());
        storageService.incrementUsage(request.getTemplateId());

        return docxResponse(template.getName() + "_filled_" + LocalDate.now() + ".docx", docxBytes);
    }

    /**
     * POST /api/documents/batch
     * Batch generation from CSV for a saved template → download .zip
     */
    @PostMapping("/batch")
    public ResponseEntity<byte[]> batch(
            @RequestParam("templateId") Long templateId,
            @RequestParam("csv") MultipartFile csvFile) throws Exception {

        byte[] zipBytes = batchGenerationService.generateBatch(templateId, csvFile.getBytes());
        TemplateEntity template = storageService.findEntityById(templateId);
        return zipResponse(template.getName() + "_batch_" + LocalDate.now() + ".zip", zipBytes);
    }

    // ─── Inline endpoints (no prior save required) ───────────────────────────

    /**
     * POST /api/documents/generate/inline
     * Multipart: file (.docx) + fields (JSON) + values (JSON) → download .docx
     * Used when the template has not been saved to the library yet.
     */
    @PostMapping("/generate/inline")
    public ResponseEntity<byte[]> generateInline(
            @RequestParam("file")   MultipartFile file,
            @RequestParam("fields") String fieldsJson,
            @RequestParam("values") String valuesJson) throws Exception {

        byte[] normalized = normalizerService.normalize(file.getBytes());
        List<FieldMetaDto> fields = objectMapper.readValue(fieldsJson, new TypeReference<>() {});
        Map<String, String> values = objectMapper.readValue(valuesJson, new TypeReference<>() {});

        byte[] docxBytes = generationService.generate(normalized, fields, values);

        String name = baseName(file.getOriginalFilename());
        return docxResponse(name + "_filled_" + LocalDate.now() + ".docx", docxBytes);
    }

    /**
     * POST /api/documents/batch/inline
     * Multipart: file (.docx) + fields (JSON) + csv → download .zip
     */
    @PostMapping("/batch/inline")
    public ResponseEntity<byte[]> batchInline(
            @RequestParam("file")   MultipartFile file,
            @RequestParam("fields") String fieldsJson,
            @RequestParam("csv")    MultipartFile csvFile) throws Exception {

        byte[] normalized = normalizerService.normalize(file.getBytes());
        List<FieldMetaDto> fields = objectMapper.readValue(fieldsJson, new TypeReference<>() {});

        byte[] zipBytes = batchGenerationService.generateBatchInline(
                normalized, fields, baseName(file.getOriginalFilename()), csvFile.getBytes());

        return zipResponse(baseName(file.getOriginalFilename()) + "_batch_" + LocalDate.now() + ".zip", zipBytes);
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private ResponseEntity<byte[]> docxResponse(String filename, byte[] bytes) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                .body(bytes);
    }

    private ResponseEntity<byte[]> zipResponse(String filename, byte[] bytes) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("application/zip"))
                .body(bytes);
    }

    private String baseName(String filename) {
        if (filename == null) return "document";
        return filename.replace(".docx", "");
    }
}
