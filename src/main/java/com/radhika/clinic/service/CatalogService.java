package com.radhika.clinic.service;

import com.radhika.clinic.domain.ServiceOffering;
import com.radhika.clinic.dto.Dtos.ServiceRequest;
import com.radhika.clinic.dto.Dtos.ServiceResponse;
import com.radhika.clinic.repository.ServiceOfferingRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {

    private final ServiceOfferingRepository repository;

    public CatalogService(ServiceOfferingRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<ServiceResponse> listActive() {
        return repository.findByActiveTrue().stream().map(CatalogService::toResponse).toList();
    }

    @Transactional
    public ServiceResponse create(ServiceRequest request) {
        ServiceOffering s = new ServiceOffering();
        s.setName(request.name().trim());
        s.setDurationMinutes(request.durationMinutes());
        s.setPrice(request.price());
        return toResponse(repository.save(s));
    }

    private static ServiceResponse toResponse(ServiceOffering s) {
        return new ServiceResponse(s.getId(), s.getName(), s.getDurationMinutes(), s.getPrice());
    }
}
