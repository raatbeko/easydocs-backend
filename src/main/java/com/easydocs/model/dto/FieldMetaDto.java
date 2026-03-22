package com.easydocs.model.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class FieldMetaDto {
    private String id;
    private String name;
    private String type;          // text | number | date | email | tel | textarea | select | boolean | signature
    private String label;
    private String hint;
    private String placeholder;
    private boolean required;
    private List<ValidationRuleDto> validation;
    private String group;
    private String conditional;
    private List<String> options;
    /** The exact raw tag text found in the template, e.g. "firstName:text|required|label:Имя" */
    private String rawTag;
}
