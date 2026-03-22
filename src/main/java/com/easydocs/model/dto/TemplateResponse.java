package com.easydocs.model.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class TemplateResponse {
    private Long id;
    private String name;
    private List<FieldMetaDto> fields;
    private List<String> fieldOrder;
    private LocalDateTime savedAt;
    private int usageCount;
    private LocalDateTime lastUsedAt;
}
