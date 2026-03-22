package com.easydocs.model.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class ParseTemplateResponse {
    private String templateName;
    private List<FieldMetaDto> fields;
}
