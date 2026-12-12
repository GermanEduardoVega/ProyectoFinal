package io.anchormind.backend.business.facade.impl;

import io.anchormind.backend.business.facade.AnxietyRecordFacade;
import io.anchormind.backend.business.facade.base.BaseFacadeImpl;
import io.anchormind.backend.business.services.AIService;
import io.anchormind.backend.business.services.AnxietyRecordService;
import io.anchormind.backend.domain.dto.AIAnalysisResponse;
import io.anchormind.backend.domain.dto.AnxietyRecordDTO;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AnxietyRecordFacadeImpl extends BaseFacadeImpl<AnxietyRecordDTO, Long, AnxietyRecordService> implements AnxietyRecordFacade {

    private final AIService aiService;

    public AnxietyRecordFacadeImpl(AnxietyRecordService anxietyRecordService, AIService aiService) {
        super(anxietyRecordService);
        this.aiService = aiService;
    }

    @Override
    public AnxietyRecordDTO analyzeAndSave(String userText, String username) {
        String cleanText = userText.trim();

        // 1. Validación rápida en BD (transacción corta de solo lectura) antes de invocar a la IA
        service.ensureActiveUserExists(username);

        // 2. Llamada HTTP externa a Gemini FUERA de cualquier transacción de PostgreSQL
        AIAnalysisResponse aiAnalysis = aiService.getAnalysisFromAI(cleanText);

        // 3. Persistencia atómica en transacción corta
        return service.saveAnalyzedRecord(cleanText, username, aiAnalysis);
    }

    @Override
    public List<AnxietyRecordDTO> findRecordsByPatient(String username) {
        return service.findRecordsByPatient(username);
    }

    @Override
    public List<AnxietyRecordDTO> findRecordsByClinic(Long clinicId) {
        return service.findRecordsByClinic(clinicId);
    }

    @Override
    public List<AnxietyRecordDTO> findAllRecords() {
        return service.findAllRecords();
    }
}
