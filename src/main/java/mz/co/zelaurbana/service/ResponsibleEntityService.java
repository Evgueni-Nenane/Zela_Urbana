package mz.co.zelaurbana.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.entity.ResponsibleEntity;
import mz.co.zelaurbana.repository.ResponsibleEntityRepository;

@Service
public class ResponsibleEntityService {

    private final ResponsibleEntityRepository responsibleEntityRepository;

    public ResponsibleEntityService(ResponsibleEntityRepository responsibleEntityRepository) {
        this.responsibleEntityRepository = responsibleEntityRepository;
    }

    @Transactional(readOnly = true)
    public List<ResponsibleEntity> getAllResponsibleEntities() {
        return responsibleEntityRepository.findAll();
    }
}
