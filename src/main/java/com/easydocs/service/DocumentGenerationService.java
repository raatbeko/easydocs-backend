package com.easydocs.service;

import com.deepoove.poi.XWPFTemplate;
import com.deepoove.poi.config.Configure;
import com.deepoove.poi.data.Pictures;
import com.deepoove.poi.data.PictureType;
import com.easydocs.model.dto.FieldMetaDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Renders a normalized .docx template with the provided values using poi-tl.
 *
 * poi-tl handles {{field}} substitution natively, including cases where Word's
 * XML splits a tag across multiple runs — no custom preprocessing needed.
 */
@Service
@Slf4j
public class DocumentGenerationService {

    /**
     * @param normalizedDocxBytes  pre-normalized template (all tags are clean {{field}} / {{@field}})
     * @param fields               field metadata to determine types
     * @param values               field name → string value (signatures are base64 data URLs)
     * @return filled .docx as byte array
     */
    public byte[] generate(
            byte[] normalizedDocxBytes,
            List<FieldMetaDto> fields,
            Map<String, String> values
    ) {
        Map<String, FieldMetaDto> fieldsByName = new HashMap<>();
        if (fields != null) {
            fields.forEach(f -> fieldsByName.put(f.getName(), f));
        }

        Map<String, Object> renderData = buildRenderData(values, fieldsByName);

        // Register HtmlRenderPolicy for every richtext field
        var configBuilder = Configure.builder().useSpringEL(false);
        if (fields != null) {
            HtmlRenderPolicy htmlPolicy = new HtmlRenderPolicy();
            fields.stream()
                    .filter(f -> "richtext".equals(f.getType()))
                    .map(FieldMetaDto::getName)
                    .forEach(name -> configBuilder.bind(name, htmlPolicy));
        }
        Configure config = configBuilder.build();

        try (XWPFTemplate template = XWPFTemplate.compile(
                new ByteArrayInputStream(normalizedDocxBytes), config)) {

            template.render(renderData);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            template.writeAndClose(out);
            return out.toByteArray();

        } catch (Exception e) {
            log.error("Document generation failed", e);
            throw new RuntimeException("Document generation failed: " + e.getMessage());
        }
    }

    private Map<String, Object> buildRenderData(
            Map<String, String> values,
            Map<String, FieldMetaDto> fieldsByName
    ) {
        Map<String, Object> data = new HashMap<>();
        if (values == null) return data;

        for (Map.Entry<String, String> entry : values.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue() != null ? entry.getValue() : "";

            FieldMetaDto field = fieldsByName.get(key);
            boolean isSignature = field != null && "signature".equals(field.getType());

            if (isSignature && !value.isEmpty()) {
                try {
                    String base64Data = value.contains(",") ? value.split(",")[1] : value;
                    byte[] imageBytes = Base64.getDecoder().decode(base64Data);
                    data.put(key, Pictures.ofBytes(imageBytes, PictureType.PNG)
                            .size(200, 60)
                            .create());
                } catch (Exception e) {
                    log.warn("Failed to decode signature for field '{}', using empty string", key);
                    data.put(key, "");
                }
            } else {
                data.put(key, value);
            }
        }
        return data;
    }
}
