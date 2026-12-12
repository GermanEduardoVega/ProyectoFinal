package io.anchormind.backend.business.services.impl;

import io.anchormind.backend.business.mapper.ClinicMapper;
import io.anchormind.backend.business.services.ClinicService;
import io.anchormind.backend.business.services.base.BaseServiceImpl;
import io.anchormind.backend.domain.dto.ClinicDTO;
import io.anchormind.backend.domain.entities.Clinic;
import io.anchormind.backend.repositories.ClinicRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ClinicServiceImpl extends BaseServiceImpl<Clinic, Long> implements ClinicService {

    private final ClinicRepository clinicRepository;
    private final ClinicMapper clinicMapper;

    public ClinicServiceImpl(ClinicRepository clinicRepository, ClinicMapper clinicMapper) {
        super(clinicRepository);
        this.clinicRepository = clinicRepository;
        this.clinicMapper = clinicMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClinicDTO> findAllActiveDTO() {
        return clinicRepository.findAllByActiveTrue().stream()
                .map(clinicMapper::toDTO)
                .toList();
    }

    @Override
    @Transactional
    public ClinicDTO createClinic(ClinicDTO dto) {
        if (clinicRepository.findByNameIgnoreCaseAndActiveTrue(dto.name().trim()).isPresent()) {
            throw new IllegalArgumentException("La clínica '" + dto.name() + "' ya se encuentra registrada.");
        }

        Clinic clinic = clinicMapper.toEntity(dto);
        return clinicMapper.toDTO(clinicRepository.save(clinic));
    }

    @Override
    @Transactional(readOnly = true)
    public ClinicDTO findActiveByIdDTO(Long id) {
        Clinic clinic = clinicRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new EntityNotFoundException("No se encontró una clínica activa con ID: " + id));
        return clinicMapper.toDTO(clinic);
    }

    @Override
    @Transactional(readOnly = true)
    public ClinicDTO findActiveByNameDTO(String name) {
        Clinic clinic = clinicRepository.findByNameIgnoreCaseAndActiveTrue(name)
                .orElseThrow(() -> new EntityNotFoundException("No se encontró una clínica activa con nombre: " + name));
        return clinicMapper.toDTO(clinic);
    }

    @Override
    @Transactional
    public ClinicDTO updateInstitutionalData(Long id, ClinicDTO dto) {
        Clinic clinic = clinicRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new EntityNotFoundException("No se encontró una clínica activa con ID: " + id));

        clinicMapper.updateInstitutionalDataFromDTO(dto, clinic);
        return clinicMapper.toDTO(clinicRepository.save(clinic));
    }

    @Override
    @Transactional
    public boolean delete(Long id) {
        Clinic clinic = clinicRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new EntityNotFoundException("No se encontró una clínica activa con ID: " + id));

        clinic.setActive(false); // Borrado lógico
        clinicRepository.save(clinic);
        return true;
    }
}
