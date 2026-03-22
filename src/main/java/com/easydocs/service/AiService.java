package com.easydocs.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class AiService {

    private final RestClient restClient;

    @Value("${easydocs.openai.api-key:}")
    private String apiKey;

    public AiService() {
        this.restClient = RestClient.builder()
                .baseUrl("https://api.openai.com")
                .build();
    }

    public String improve(String text, String mode) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new RuntimeException("OpenAI API key not configured");
        }

        Map<String, Object> body = Map.of(
                "model", "gpt-4o-mini",
                "messages", List.of(
                        Map.of("role", "system", "content", buildSystemPrompt(mode)),
                        Map.of("role", "user", "content", text)
                )
        );

        Map<?, ?> response = restClient.post()
                .uri("/v1/chat/completions")
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Map.class);

        if (response == null) throw new RuntimeException("Empty response from OpenAI");

        List<?> choices = (List<?>) response.get("choices");
        if (choices == null || choices.isEmpty()) throw new RuntimeException("No choices in response");

        Map<?, ?> message = (Map<?, ?>) ((Map<?, ?>) choices.get(0)).get("message");
        String result = (String) message.get("content");
        if (result == null || result.isBlank()) throw new RuntimeException("Empty content in response");

        return result.strip();
    }

    private String buildSystemPrompt(String mode) {
        return switch (mode) {
            case "formal" -> """
                    Ты редактор официальных документов. Перепиши текст пользователя в официально-деловом стиле:
                    — исправь грамматику, орфографию и пунктуацию
                    — замени разговорные выражения на официальные
                    — используй вежливые формулировки
                    — сохрани исходный смысл и все факты
                    Верни ТОЛЬКО исправленный текст, без пояснений и комментариев.
                    """;
            default -> """
                    Ты редактор текста. Исправь грамматику, орфографию и пунктуацию в тексте пользователя.
                    Не меняй стиль и смысл — только исправь ошибки.
                    Верни ТОЛЬКО исправленный текст, без пояснений и комментариев.
                    """;
        };
    }
}
