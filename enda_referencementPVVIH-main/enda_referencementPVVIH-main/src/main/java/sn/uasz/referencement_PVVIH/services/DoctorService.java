package sn.uasz.referencement_PVVIH.services;

import org.springframework.stereotype.Service;
import sn.uasz.referencement_PVVIH.dtos.DoctorDto;
import sn.uasz.referencement_PVVIH.mappers.ReferenceMapper;
import sn.uasz.referencement_PVVIH.repositories.DoctorRepository;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final ReferenceMapper referenceMapper;  // <-- Injection ici

    public DoctorService(DoctorRepository doctorRepository, ReferenceMapper referenceMapper) {
        this.doctorRepository = doctorRepository;
        this.referenceMapper = referenceMapper;  // <-- Assigne le mapper
    }

    public List<DoctorDto> getAllDoctors() {
        return doctorRepository.findAll()
                .stream()
                .map(referenceMapper::toDoctorDto)  // <-- Utilise l'instance injectée
                .collect(Collectors.toList());
    }
}
