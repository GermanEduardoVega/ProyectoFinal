package io.anchormind.backend.business.services;

import io.anchormind.backend.business.services.base.BaseService;
import io.anchormind.backend.domain.dto.AIAnalysisResponse;
import io.anchormind.backend.domain.dto.AnxietyRecordDTO;
import io.anchormind.backend.domain.entities.AnxietyRecord;

import java.util.List;

public interface AnxietyRecordService extends BaseService<AnxietyRecord, Long> {
    void ensureActiveUserExists(String username);

    AnxietyRecordDTO saveAnalyzedRecord(String cleanText, String username, AIAnalysisResponse aiAnalysis);

    List<AnxietyRecordDTO> findAllRecords();

    List<AnxietyRecordDTO> findRecordsByPatient(String username);

    List<AnxietyRecordDTO> findRecordsByClinic(Long clinicId);
}
