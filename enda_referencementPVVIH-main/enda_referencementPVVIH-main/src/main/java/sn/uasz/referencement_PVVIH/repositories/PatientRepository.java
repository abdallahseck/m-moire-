package sn.uasz.referencement_PVVIH.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import sn.uasz.referencement_PVVIH.entities.Doctor;
import sn.uasz.referencement_PVVIH.entities.Patient;

import java.util.List;
import java.util.Optional;

public interface PatientRepository extends JpaRepository<Patient, String> {
    List<Patient> findByDoctorCreate_CodeDoctor(String codeDoctor);
    boolean existsByCodePatient(String codePatient);
    boolean existsByPseudo(String pseudo);
    Optional<Patient> findByCodePatient(String codePatient);

}
