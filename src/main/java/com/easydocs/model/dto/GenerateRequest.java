package com.easydocs.model.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Map;

@Data
public class GenerateRequest {
    @NotNull
    private Long templateId;
    /** Field name → value (signature fields contain base64 data URLs) */
    private Map<String, String> values;
    /** Repeatable group name → list of row maps */
    private Map<String, Object> repeatableGroups;
}
