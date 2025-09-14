package sn.uasz.referencement_PVVIH.controllers;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import sn.uasz.referencement_PVVIH.dtos.DoctorDto;
import sn.uasz.referencement_PVVIH.mappers.ReferenceMapper;
import sn.uasz.referencement_PVVIH.repositories.DoctorRepository;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@CrossOrigin(origins = "http://localhost:3000")
@RequestMapping("/api/doctors")
public class DoctorController {

    private final DoctorRepository repository;
    private final ReferenceMapper referenceMapper;

    // Injection via constructeur
    public DoctorController(DoctorRepository repository, ReferenceMapper referenceMapper) {
        this.repository = repository;
        this.referenceMapper = referenceMapper;
    }
    @PreAuthorize("hasRole('DOCTOR') or hasRole('ASSISTANT')")
    @GetMapping
    public List<DoctorDto> getAll() {
        return repository.findAll().stream()
                .map(referenceMapper::toDoctorDto)  // <- Utilise l'instance injectée !
                .collect(Collectors.toList());
    }
}
