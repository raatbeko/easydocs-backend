package com.easydocs.model.dto;

import lombok.Data;

@Data
public class ValidationRuleDto {
    private String type;   // min | max | pattern | minDate | maxDate
    private String value;
}
