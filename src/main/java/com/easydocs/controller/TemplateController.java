package com.easydocs.controller;

import com.easydocs.model.dto.FieldMetaDto;
import com.easydocs.model.dto.ParseTemplateResponse;
import com.easydocs.model.dto.SaveTemplateRequest;
import com.easydocs.model.dto.TemplateResponse;
import com.easydocs.model.entity.TemplateEntity;
import com.easydocs.model.entity.UserEntity;
import com.easydocs.service.DocumentNormalizerService;
import com.easydocs.service.TemplateParserService;
import com.easydocs.service.TemplateStorageService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/templates")
@RequiredArgsConstructor
public class TemplateController {

    private final TemplateParserService parserService;
    private final DocumentNormalizerService normalizerService;
    private final TemplateStorageService storageService;
    private final ObjectMapper objectMapper;

    /** POST /api/templates/parse — extract fields, do NOT save */
    @PostMapping("/parse")
    public ResponseEntity<ParseTemplateResponse> parse(
            @RequestParam("file") MultipartFile file) throws Exception {

        String name = file.getOriginalFilename();
        if (name != null) name = name.replace(".docx", "");

        List<FieldMetaDto> fields = parserService.parse(file.getBytes());

        return ResponseEntity.ok(ParseTemplateResponse.builder()
                .templateName(name)
                .fields(fields)
                .build());
    }

    /** POST /api/templates — save template to user's library */
    @PostMapping
    public ResponseEntity<TemplateResponse> save(
            @RequestParam("file")     MultipartFile file,
            @RequestParam("metadata") String metadataJson,
            @AuthenticationPrincipal UserEntity user) throws Exception {

        byte[] originalBytes  = file.getBytes();
        byte[] normalizedBytes = normalizerService.normalize(originalBytes);
        SaveTemplateRequest req = objectMapper.readValue(metadataJson, SaveTemplateRequest.class);

        return ResponseEntity.ok(storageService.save(originalBytes, normalizedBytes, req, user));
    }

    /** GET /api/templates — list current user's saved templates */
    @GetMapping
    public ResponseEntity<List<TemplateResponse>> list(
            @AuthenticationPrincipal UserEntity user) {
        return ResponseEntity.ok(storageService.findAll(user));
    }

    /** GET /api/templates/{id}/file — download original .docx (only owner) */
    @GetMapping("/{id}/file")
    public ResponseEntity<byte[]> getFile(
            @PathVariable Long id,
            @AuthenticationPrincipal UserEntity user) {
        TemplateEntity entity = storageService.findEntityByIdAndUser(id, user);
        String filename = entity.getName() + ".docx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                .body(entity.getOriginalFile());
    }

    /** DELETE /api/templates/{id} — only owner can delete */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal UserEntity user) {
        storageService.delete(id, user);
        return ResponseEntity.noContent().build();
    }
}
