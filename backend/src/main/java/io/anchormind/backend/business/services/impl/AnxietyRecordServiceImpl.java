package io.anchormind.backend.business.services.impl;

import io.anchormind.backend.business.mapper.AnxietyRecordMapper;
import io.anchormind.backend.business.services.AnxietyRecordService;
import io.anchormind.backend.business.services.base.BaseServiceImpl;
import io.anchormind.backend.domain.dto.AIAnalysisResponse;
import io.anchormind.backend.domain.dto.AnxietyRecordDTO;
import io.anchormind.backend.domain.entities.AnxietyRecord;
import io.anchormind.backend.domain.entities.User;
import io.anchormind.backend.domain.exceptions.AIServiceException;
import io.anchormind.backend.repositories.AnxietyRecordRepository;
import io.anchormind.backend.repositories.ClinicRepository;
import io.anchormind.backend.repositories.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AnxietyRecordServiceImpl extends BaseServiceImpl<AnxietyRecord, Long> implements AnxietyRecordService {

    private final AnxietyRecordRepository recordRepository;
    private final ClinicRepository clinicRepository;
    private final UserRepository userRepository;
    private final AnxietyRecordMapper recordMapper;

    public AnxietyRecordServiceImpl(AnxietyRecordRepository recordRepository,
                                    ClinicRepository clinicRepository,
                                    UserRepository userRepository,
                                    AnxietyRecordMapper recordMapper) {
        super(recordRepository);
        this.recordRepository = recordRepository;
        this.clinicRepository = clinicRepository;
        this.userRepository = userRepository;
        this.recordMapper = recordMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public void ensureActiveUserExists(String username) {
        userRepository.findActiveByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado o inactivo: " + username));
    }

    @Override
    @Transactional
    public AnxietyRecordDTO saveAnalyzedRecord(String cleanText, String username, AIAnalysisResponse aiAnalysis) {
        if (aiAnalysis == null) {
            throw new AIServiceException("No se recibió un análisis válido de la IA para persistir.");
        }

        User user = userRepository.findActiveByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado o inactivo: " + username));

        AnxietyRecord record = new AnxietyRecord();
        record.setUser(user);
        record.setRawInput(cleanText);
        record.setTimeStamp(LocalDateTime.now());
        record.setActive(true);

        record.setAnxietyLevel(aiAnalysis.getAnxietyLevel());
        record.setTriggerIdentified(aiAnalysis.getTriggerIdentified());
        record.setTechnique(aiAnalysis.getTechnique());
        record.setApplicability(aiAnalysis.getApplicability());
        record.setAwarenessMessage(aiAnalysis.getAwarenessMessage());
        record.setActionSteps(aiAnalysis.getActionSteps());

        String resumen = String.format(
                "Nivel: %d | Gatillo: %s | Técnica: %s",
                aiAnalysis.getAnxietyLevel(),
                aiAnalysis.getTriggerIdentified(),
                aiAnalysis.getTechnique()
        );
        record.setAiResponseJson(resumen);

        return recordMapper.toDTO(recordRepository.save(record));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnxietyRecordDTO> findAllRecords() {
        return recordRepository.findAllActiveWithUserAndClinic().stream()
                .map(recordMapper::toDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnxietyRecordDTO> findRecordsByPatient(String username) {
        User user = userRepository.findActiveByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("El usuario '" + username + "' no existe o está inactivo."));

        return recordRepository.findByUserId(user.getId())
                .stream()
                .map(recordMapper::toDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnxietyRecordDTO> findRecordsByClinic(Long clinicId) {
        if (clinicRepository.findByIdAndActiveTrue(clinicId).isEmpty()) {
            throw new EntityNotFoundException("La clínica con ID " + clinicId + " no existe o está inactiva.");
        }
        return recordRepository.findAllByClinicId(clinicId).stream()
                .map(recordMapper::toDTO)
                .toList();
    }
}

