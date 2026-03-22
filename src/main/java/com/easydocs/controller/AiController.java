package com.easydocs.controller;

import com.easydocs.service.AiService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiService aiService;

    @PostMapping("/improve")
    public ResponseEntity<?> improve(@RequestBody ImproveRequest request) {
        if (request.getText() == null || request.getText().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Text is empty"));
        }
        try {
            String improved = aiService.improve(request.getText(), request.getMode());
            return ResponseEntity.ok(Map.of("result", improved));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("message", e.getMessage()));
        }
    }

    @Data
    public static class ImproveRequest {
        private String text;
        private String mode = "grammar"; // "grammar" | "formal"
    }
}
