package sn.uasz.referencement_PVVIH.controllers;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import sn.uasz.referencement_PVVIH.dtos.PatientDto;
import sn.uasz.referencement_PVVIH.services.PatientService;

import java.util.List;

@RestController
@CrossOrigin(origins = "http://localhost:3000")
@RequestMapping("/api/patients")
public class PatientController {

    private final PatientService service;

    public PatientController(PatientService service) {
        this.service = service;
    }
    @PreAuthorize("hasRole('DOCTOR') or hasRole('ASSISTANT')")
    @GetMapping
    public List<PatientDto> getAll() {
        return service.getAll();
    }

    @PostMapping
    public PatientDto create(@RequestBody PatientDto dto) {
        return service.create(dto);
    }
    @PreAuthorize("hasRole('DOCTOR') ")
    @PutMapping("/{codePatient}")
    public PatientDto update(@PathVariable String codePatient, @RequestBody PatientDto dto) {
        return service.update(codePatient, dto);
    }
    @PreAuthorize("hasRole('DOCTOR') ")
    @DeleteMapping("/{codePatient}")
    public void delete(@PathVariable String codePatient) {
        service.delete(codePatient);
    }
}
