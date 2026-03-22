package com.easydocs.service;

import com.easydocs.model.dto.FieldMetaDto;
import com.easydocs.model.dto.SaveTemplateRequest;
import com.easydocs.model.dto.TemplateResponse;
import com.easydocs.model.entity.TemplateEntity;
import com.easydocs.model.entity.UserEntity;
import com.easydocs.repository.TemplateRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class TemplateStorageService {

    private final TemplateRepository repository;
    private final ObjectMapper objectMapper;

    @Transactional
    public TemplateResponse save(byte[] originalBytes, byte[] normalizedBytes, SaveTemplateRequest req, UserEntity user) {
        try {
            TemplateEntity entity = new TemplateEntity();
            entity.setUser(user);
            entity.setName(req.getName());
            entity.setOriginalFile(originalBytes);
            entity.setNormalizedFile(normalizedBytes);
            entity.setFieldsJson(objectMapper.writeValueAsString(req.getFields()));
            entity.setFieldOrderJson(objectMapper.writeValueAsString(req.getFieldOrder()));
            entity.setSavedAt(LocalDateTime.now());
            entity.setUsageCount(0);
            entity = repository.save(entity);
            return toResponse(entity);
        } catch (Exception e) {
            throw new RuntimeException("Failed to save template: " + e.getMessage());
        }
    }

    public List<TemplateResponse> findAll(UserEntity user) {
        return repository.findAllByUserOrderBySavedAtDesc(user).stream()
                .map(this::toResponse)
                .toList();
    }

    public TemplateEntity findEntityById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Template not found: " + id));
    }

    public TemplateEntity findEntityByIdAndUser(Long id, UserEntity user) {
        return repository.findByIdAndUser(id, user)
                .orElseThrow(() -> new RuntimeException("Template not found or access denied: " + id));
    }

    @Transactional
    public void delete(Long id, UserEntity user) {
        TemplateEntity entity = findEntityByIdAndUser(id, user);
        repository.delete(entity);
    }

    @Transactional
    public void incrementUsage(Long id) {
        repository.findById(id).ifPresent(e -> {
            e.setUsageCount(e.getUsageCount() + 1);
            e.setLastUsedAt(LocalDateTime.now());
            repository.save(e);
        });
    }

    // ─── Mapping ────────────────────────────────────────────────────────────

    private TemplateResponse toResponse(TemplateEntity entity) {
        try {
            List<FieldMetaDto> fields = objectMapper.readValue(
                    entity.getFieldsJson(), new TypeReference<>() {});
            List<String> order = entity.getFieldOrderJson() != null
                    ? objectMapper.readValue(entity.getFieldOrderJson(), new TypeReference<>() {})
                    : List.of();
            return TemplateResponse.builder()
                    .id(entity.getId())
                    .name(entity.getName())
                    .fields(fields)
                    .fieldOrder(order)
                    .savedAt(entity.getSavedAt())
                    .usageCount(entity.getUsageCount())
                    .lastUsedAt(entity.getLastUsedAt())
                    .build();
        } catch (Exception e) {
            throw new RuntimeException("Failed to deserialize template: " + e.getMessage());
        }
    }
}
