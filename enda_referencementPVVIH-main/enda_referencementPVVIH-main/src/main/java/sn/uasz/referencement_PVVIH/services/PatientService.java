package sn.uasz.referencement_PVVIH.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import jakarta.transaction.Transactional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import sn.uasz.referencement_PVVIH.dtos.PatientDto;
import sn.uasz.referencement_PVVIH.entities.AssistantSocial;
import sn.uasz.referencement_PVVIH.entities.Doctor;
import sn.uasz.referencement_PVVIH.entities.Patient;
import sn.uasz.referencement_PVVIH.entities.User;
import sn.uasz.referencement_PVVIH.mappers.ReferenceMapper;
import sn.uasz.referencement_PVVIH.repositories.AssistantSocialRepository;
import sn.uasz.referencement_PVVIH.repositories.DoctorRepository;
import sn.uasz.referencement_PVVIH.repositories.PatientRepository;
import sn.uasz.referencement_PVVIH.repositories.UserRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Collectors;

@Service
public class PatientService {

    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final ReferenceMapper referenceMapper;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AssistantSocialRepository assistant;


    public PatientService(PatientRepository patientRepository, DoctorRepository doctorRepository, ReferenceMapper referenceMapper, UserRepository userRepository, PasswordEncoder passwordEncoder, AssistantSocialRepository assistant) {
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.referenceMapper = referenceMapper;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.assistant = assistant;
    }

    public List<PatientDto> getAll() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication.getName(); // le username du User connecté

        // Chercher si c'est un médecin
        Optional<Doctor> doctorOpt = doctorRepository.findByUtilisateur_Username(username);

        // Chercher si c'est un assistant social
        Optional<AssistantSocial> assistantOpt = assistant.findByUtilisateur_Username(username);

        List<Patient> patients = new ArrayList<>();

        if (doctorOpt.isPresent()) {
            Doctor doctor = doctorOpt.get();
            patients = patientRepository.findByDoctorCreate_CodeDoctor(doctor.getCodeDoctor());
        } else if (assistantOpt.isPresent()) {
            AssistantSocial social = assistantOpt.get();
            // récupérer les patients liés à l’hôpital de cet assistant
            patients = patientRepository.findAll().stream()
                    .filter(p -> p.getDoctorCreate() != null
                            && p.getDoctorCreate().getHopital().equals(social.getHopital()))
                    .toList();
        } else {
            throw new RuntimeException("Utilisateur non reconnu comme médecin ni assistant social");
        }

        return patients.stream()
                .map(referenceMapper::toPatientDto)
                .collect(Collectors.toList());
    }

    private String generateAlphaNumericCode(int length) {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        StringBuilder code = new StringBuilder();
        Random random = new Random();
        for (int i = 0; i < length; i++) {
            code.append(chars.charAt(random.nextInt(chars.length())));
        }
        return code.toString();
    }

    @Transactional
    public PatientDto create(PatientDto dto) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String currentUsername = authentication.getName();

        User currentUser = userRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new RuntimeException("Utilisateur authentifié introuvable"));

        if (!"DOCTOR".equalsIgnoreCase(currentUser.getProfil())) {
            throw new RuntimeException("Seuls les médecins peuvent créer des patients");
        }

        Patient patient = referenceMapper.toPatient(dto);

        // Attribution du médecin créateur
        if (dto.getDoctorCreateCode() != null) {
            doctorRepository.findByCodeDoctor(dto.getDoctorCreateCode())
                    .ifPresent(patient::setDoctorCreate);
        } else {
            doctorRepository.findByUtilisateur_Username(currentUser.getUsername())
                    .ifPresent(patient::setDoctorCreate);
        }

        // Gestion du username patient (champ username dans User)
        String patientUsername = dto.getUsername();
        if (patientUsername == null || patientUsername.isBlank()) {
            if (dto.getNomUtilisateur() != null && dto.getPrenomUtilisateur() != null) {
                patientUsername = (dto.getNomUtilisateur() + dto.getPrenomUtilisateur())
                        .replaceAll("\\s+", "")
                        .toLowerCase();
            } else {
                throw new RuntimeException("Le patient doit avoir un username ou nom/prénom.");
            }
        }

        // Création utilisateur patient si inexistant
        User patientUser = userRepository.findByUsername(patientUsername).orElse(null);
        if (patientUser == null) {
            patientUser = User.builder()
                    .username(patientUsername)
                    .nom(dto.getNomUtilisateur())
                    .prenom(dto.getPrenomUtilisateur())
                    .nationalite(dto.getNationalite())
                    .profil("PATIENT")
                    .active(true)
                    .password(passwordEncoder.encode(dto.getPassword()))
                    .dateCreation(LocalDateTime.now())
                    .build();
            patientUser = userRepository.save(patientUser);
        }
        patient.setUtilisateur(patientUser);

        // Génération code patient unique (8 caractères alphanumériques)
        String codePatient;
        do {
            codePatient = generateAlphaNumericCode(8);
        } while (patientRepository.existsByCodePatient(codePatient));
        patient.setCodePatient(codePatient);

        // Génération pseudo unique (6 caractères alphanumériques)
        String pseudo;
        do {
            pseudo = generateAlphaNumericCode(6);
        } while (patientRepository.existsByPseudo(pseudo)); // <-- Assure-toi d'avoir cette méthode dans PatientRepository
        patient.setPseudo(pseudo);

        Patient savedPatient = patientRepository.save(patient);

        System.out.println("Patient user id: " +
                (patient.getUtilisateur() != null ? patient.getUtilisateur().getId() : "null"));

        return referenceMapper.toPatientDto(savedPatient);
    }


    @Transactional
    public PatientDto update(String codePatient, PatientDto dto) {
        // Recherche patient existant
        Patient existing = patientRepository.findById(codePatient)
                .orElseThrow(() -> new RuntimeException("Patient non trouvé avec codePatient: " + codePatient));

        // Met à jour les champs simples
        existing.setAdressePermanent(dto.getAdressePermanent());
        existing.setAdresseTemporaire(dto.getAdresseTemporaire());
        existing.setAge(dto.getAge());
        existing.setDateNaissance(dto.getDateNaissance());
        existing.setProfession(dto.getProfession());
        existing.setPseudo(dto.getPseudo());
        existing.setSexe(dto.getSexe());
        existing.setStatutMatrimoniale(dto.getStatutMatrimoniale());
        existing.setTelephone(dto.getTelephone());

        // Met à jour le doctorCreate si fourni
        if (dto.getDoctorCreateCode() != null) {
            doctorRepository.findByCodeDoctor(dto.getDoctorCreateCode())
                    .ifPresent(existing::setDoctorCreate);
        }

        // Mise à jour ou création de l'utilisateur lié
        String patientUsername = dto.getUsername();
        if (patientUsername == null || patientUsername.isBlank()) {
            if (dto.getNomUtilisateur() != null && dto.getPrenomUtilisateur() != null) {
                patientUsername = (dto.getNomUtilisateur() + dto.getPrenomUtilisateur())
                        .replaceAll("\\s+", "")
                        .toLowerCase();
            } else {
                throw new RuntimeException("Le patient doit être lié à un utilisateur avec un username ou nom/prénom.");
            }
        }

        User patientUser = userRepository.findByUsername(patientUsername).orElse(null);

        if (patientUser == null) {
            // Création si utilisateur inexistant
            patientUser = User.builder()
                    .username(patientUsername)
                    .nom(dto.getNomUtilisateur())
                    .prenom(dto.getPrenomUtilisateur())
                    .nationalite(dto.getNationalite())
                    .profil("PATIENT")
                    .active(true)
                    // Pour update, si mot de passe changé, encode le sinon garde l'ancien
                    .password(dto.getPassword() != null ? passwordEncoder.encode(dto.getPassword()) : null)
                    .dateCreation(LocalDateTime.now())
                    .build();
            patientUser = userRepository.save(patientUser);
        } else {
            // Mise à jour partielle des infos utilisateur existant
            patientUser.setNom(dto.getNomUtilisateur());
            patientUser.setPrenom(dto.getPrenomUtilisateur());
            patientUser.setNationalite(dto.getNationalite());
            if (dto.getPassword() != null && !dto.getPassword().isBlank()) {
                patientUser.setPassword(passwordEncoder.encode(dto.getPassword()));
            }
            userRepository.save(patientUser);
        }

        existing.setUtilisateur(patientUser);

        Patient saved = patientRepository.save(existing);
        return referenceMapper.toPatientDto(saved);
    }
    @Transactional
    public void delete(String codePatient) {
        Patient patient = patientRepository.findById(codePatient)
                .orElseThrow(() -> new RuntimeException("Patient non trouvé avec codePatient: " + codePatient));

        User user = patient.getUtilisateur();

        // Supprimer le patient d'abord
        patientRepository.delete(patient);

        if (user != null) {
            // Vérifier si cet utilisateur est référencé dans doctor
            boolean isReferencedInDoctor = doctorRepository.existsByUtilisateur(user);
            if (isReferencedInDoctor) {
                // Option 1: supprimer le doctor lié
                doctorRepository.deleteByUtilisateur(user);

                // Option 2: ou lever une exception
                // throw new RuntimeException("Impossible de supprimer l'utilisateur, référencé par un doctor");
            }

            // Supprimer l'utilisateur
            userRepository.delete(user);
        }
    }

}
