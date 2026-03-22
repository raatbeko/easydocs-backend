package com.easydocs.model.dto;

import lombok.Data;

import java.util.List;

@Data
public class SaveTemplateRequest {
    private String name;
    private List<FieldMetaDto> fields;
    private List<String> fieldOrder;
}
