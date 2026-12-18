package mz.co.zelaurbana.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import mz.co.zelaurbana.dto.ResponsibleEntityResponse;
import mz.co.zelaurbana.service.ResponsibleEntityService;

@RestController
@RequestMapping("/responsible-entities")
public class ResponsibleEntityController {

    private final ResponsibleEntityService responsibleEntityService;

    public ResponsibleEntityController(ResponsibleEntityService responsibleEntityService) {
        this.responsibleEntityService = responsibleEntityService;
    }

    @GetMapping
    public List<ResponsibleEntityResponse> list() {
        return responsibleEntityService.getAllResponsibleEntities().stream()
                .map(ResponsibleEntityResponse::from)
                .toList();
    }
}
