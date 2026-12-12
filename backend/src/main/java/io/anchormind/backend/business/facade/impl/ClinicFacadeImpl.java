package io.anchormind.backend.business.facade.impl;

import io.anchormind.backend.business.facade.ClinicFacade;
import io.anchormind.backend.business.facade.base.BaseFacadeImpl;
import io.anchormind.backend.business.services.ClinicService;
import io.anchormind.backend.domain.dto.ClinicDTO;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ClinicFacadeImpl extends BaseFacadeImpl<ClinicDTO, Long, ClinicService> implements ClinicFacade {

    public ClinicFacadeImpl(ClinicService clinicService) {
        super(clinicService);
    }

    @Override
    public List<ClinicDTO> findAll() throws Exception {
        return service.findAllActiveDTO();
    }

    @Override
    public ClinicDTO save(ClinicDTO clinicDTO) throws Exception {
        return service.createClinic(clinicDTO);
    }

    @Override
    public ClinicDTO findById(Long id) throws Exception {
        return service.findActiveByIdDTO(id);
    }

    @Override
    public ClinicDTO findByName(String name) throws Exception {
        return service.findActiveByNameDTO(name);
    }

    @Override
    public ClinicDTO updateInstitutionalData(Long id, ClinicDTO dto) throws Exception {
        return service.updateInstitutionalData(id, dto);
    }

    @Override
    public void delete(Long id) throws Exception {
        service.delete(id);
    }
}
