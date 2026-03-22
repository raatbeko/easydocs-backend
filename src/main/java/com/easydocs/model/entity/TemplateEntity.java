package com.easydocs.model.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "templates")
@Data
public class TemplateEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(nullable = false)
    private String name;

    /** Original .docx bytes as uploaded */
    @Lob
    @Column(nullable = false, columnDefinition = "BLOB")
    private byte[] originalFile;

    /**
     * Normalized .docx bytes: all {{field:type|options}} converted to {{field}},
     * signature fields converted to {{@field}} for poi-tl image rendering.
     */
    @Lob
    @Column(nullable = false, columnDefinition = "BLOB")
    private byte[] normalizedFile;

    /** JSON-serialized List<FieldMetaDto> */
    @Column(nullable = false, columnDefinition = "CLOB")
    private String fieldsJson;

    /** JSON-serialized List<String> (field name order) */
    @Column(columnDefinition = "CLOB")
    private String fieldOrderJson;

    @Column(nullable = false)
    private LocalDateTime savedAt;

    @Column(nullable = false)
    private int usageCount = 0;

    private LocalDateTime lastUsedAt;
}
