package com.thornes.kapture.web;

import com.thornes.kapture.dto.AdminDto;
import com.thornes.kapture.service.AnalyseService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
public class AnalyseController {

    private final AnalyseService service;

    public AnalyseController(AnalyseService service) {
        this.service = service;
    }

    @GetMapping("/analyse")
    public AdminDto.Analysis analyse() {
        return service.analyser();
    }
}
