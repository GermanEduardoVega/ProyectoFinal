package io.anchormind.backend.business.services;

import io.anchormind.backend.domain.dto.AIAnalysisResponse;
import io.anchormind.backend.domain.dto.GeminiResponse;
import io.anchormind.backend.domain.exceptions.AIServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Service
public class AIService {

    private static final String GEMINI_HOST = "generativelanguage.googleapis.com";
    private static final String GEMINI_PATH = "/v1beta/models/gemini-2.5-flash:generateContent";
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(20);
    private static final Logger log = LoggerFactory.getLogger(AIService.class);

    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    @Value("${gemini.api.key}")
    private String apiKey;

    public AIService(WebClient.Builder webClientBuilder, ObjectMapper objectMapper) {
        this.webClient = webClientBuilder.build();
        this.objectMapper = objectMapper;
    }

    public AIAnalysisResponse getAnalysisFromAI(String userSentimentText) {
        if (apiKey == null || apiKey.isBlank() || "placeholder_key".equals(apiKey.trim())) {
            throw new AIServiceException("La clave de API de Gemini no está configurada correctamente.");
        }

        String prompt = buildPrompt(userSentimentText);

        var requestBody = Map.of(
                "contents", List.of(
                        Map.of("parts", List.of(Map.of("text", prompt)))
                ),
                "generationConfig", Map.of(
                        "responseMimeType", "application/json"
                )
        );

        try {
            String rawResponse = webClient.post()
                    .uri(uriBuilder -> uriBuilder
                            .scheme("https")
                            .host(GEMINI_HOST)
                            .path(GEMINI_PATH)
                            .queryParam("key", apiKey.trim())
                            .build())
                    .header("Content-Type", "application/json")
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(GeminiResponse.class)
                    .timeout(REQUEST_TIMEOUT)
                    .map(this::extractTextFromResponse)
                    .block();

            return parseJsonResponse(rawResponse);

        } catch (AIServiceException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Error al conectar con Gemini API: {}", ex.getMessage(), ex);
            throw new AIServiceException("No se pudo obtener el análisis de la IA en este momento.", ex);
        }
    }

    private String buildPrompt(String text) {
        String cleanText = text.replace("\"", "\\\"").replace("\n", " ");
        return String.format(
                "Analiza el siguiente texto de un paciente con ansiedad: '%s'. " +
                        "Responde estrictamente un JSON con esta estructura exacta: " +
                        "{\"anxietyLevel\": número entero del 1 al 10, \"triggerIdentified\": \"texto\", \"technique\": \"texto\", \"applicability\": \"texto\", \"awarenessMessage\": \"texto\", \"actionSteps\": [\"texto\", \"texto\", \"texto\"]}",
                cleanText
        );
    }

    private String extractTextFromResponse(GeminiResponse response) {
        if (response == null || response.getCandidates() == null || response.getCandidates().isEmpty()) {
            throw new AIServiceException("La API de IA devolvió una respuesta sin candidatos.");
        }

        GeminiResponse.Candidate firstCandidate = response.getCandidates().get(0);
        if (firstCandidate == null || firstCandidate.getContent() == null
                || firstCandidate.getContent().getParts() == null
                || firstCandidate.getContent().getParts().isEmpty()) {
            throw new AIServiceException("La API de IA devolvió un candidato sin contenido.");
        }

        GeminiResponse.Part firstPart = firstCandidate.getContent().getParts().get(0);
        if (firstPart == null || firstPart.getText() == null || firstPart.getText().isBlank()) {
            throw new AIServiceException("La API de IA devolvió un texto vacío.");
        }

        return firstPart.getText();
    }

    private AIAnalysisResponse parseJsonResponse(String rawResponse) {
        if (rawResponse == null || rawResponse.isBlank()) {
            throw new AIServiceException("No se recibió contenido JSON desde la IA.");
        }

        try {
            String jsonClean = rawResponse.replaceAll("```json", "")
                    .replaceAll("```", "")
                    .trim();
            log.debug("JSON limpio recibido de IA: {}", jsonClean);
            AIAnalysisResponse parsed = objectMapper.readValue(jsonClean, AIAnalysisResponse.class);
            validateAnalysisResponse(parsed);
            return parsed;
        } catch (AIServiceException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Error al parsear el JSON de la IA: {}", ex.getMessage(), ex);
            throw new AIServiceException("La respuesta de la IA no tuvo un formato JSON válido.", ex);
        }
    }

    private void validateAnalysisResponse(AIAnalysisResponse response) {
        if (response == null
                || response.getAnxietyLevel() == null
                || response.getAnxietyLevel() < 1
                || response.getAnxietyLevel() > 10
                || response.getTechnique() == null
                || response.getTechnique().isBlank()) {
            throw new AIServiceException("El análisis devuelto por la IA está incompleto o fuera de rango.");
        }
    }
}
