package sn.uasz.referencement_PVVIH.services;
import java.time.LocalDateTime;
import java.util.ArrayList;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import sn.uasz.referencement_PVVIH.dtos.*;
import sn.uasz.referencement_PVVIH.entities.*;
import sn.uasz.referencement_PVVIH.mappers.ReferenceMapper;
import sn.uasz.referencement_PVVIH.repositories.*;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReferenceService {
    private final ReferenceRepository repository;
    private final ReferenceMapper mapper;
    private final AssistantSocialRepository assistantRepo;
    private final DoctorRepository  doctorRepo;
    private  final PatientRepository patientRepo;
    private final UserRepository userRepository;
private final  MotifRepository motifRepository;
    @PersistenceContext
    private EntityManager entityManager;
    @Transactional
    public Reference createReference(ReferenceDto dto) {
        Reference ref = mapper.toReference(dto);

        // --- Utilisateur connecté ---
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String role = auth.getAuthorities().toString();
        String username = auth.getName();

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("Utilisateur connecté introuvable"));

        // --- Médecin destinataire ---
        if (dto.getCodeMedecin() != null && !dto.getCodeMedecin().isEmpty()) {
            Doctor medecinDest = doctorRepo.findByCodeDoctor(dto.getCodeMedecin())
                    .orElseThrow(() -> new RuntimeException("Médecin destinataire introuvable"));
            ref.setMedecin(medecinDest);
        }

        // --- Patient ---
        Patient patient = patientRepo.findByCodePatient(dto.getPatientId())
                .orElseThrow(() -> new RuntimeException("Patient introuvable"));
        ref.setPatient(patient);
        ref.setSite("");
        ref.setType("reference");

        // --- Gestion rôle ---
        if (role.contains("DOCTOR")) {
            Doctor medecinAuteur = doctorRepo.findByUtilisateur(user)
                    .orElseThrow(() -> new RuntimeException("Médecin connecté introuvable"));
            if (ref.getDate() == null) {
                ref.setDate(LocalDateTime.now());
            }

            ref.setMedecinAuteur(medecinAuteur);
            ref.setAssistantSocial(null);
            ref.setEtat(false);
            ref.setValidation(true); // médecin valide direct

        } else if (role.contains("ASSISTANT")) {
            AssistantSocial assistant = assistantRepo.findByUtilisateur(user)
                    .orElseThrow(() -> new RuntimeException("Assistant social introuvable"));

            Doctor doctorCreatePatient = patient.getDoctorCreate();
            if (doctorCreatePatient == null) {
                throw new RuntimeException("Le patient n’a pas de médecin créateur associé");
            }
            if (!assistant.getHopital().getId().equals(doctorCreatePatient.getHopital().getId())) {
                throw new RuntimeException("L’assistant ne peut pas référencer un patient d’un autre hôpital");
            }

            ref.setValidation(false);
            ref.setEtat(false);
            ref.setMedecinAuteur(null);

            // 🔑 récupérer un proxy managé au lieu de passer directement l’assistant
            AssistantSocial managedAssistant = entityManager.getReference(
                    AssistantSocial.class, assistant.getCodeAssistant()
            );
            ref.setAssistantSocial(managedAssistant);
        }
        // --- Renseignements cliniques ---
        if (dto.getRenseignementClinique() != null) {
            RenseignementClinique rc = mapper.toRenseignementClinique(dto.getRenseignementClinique());
            rc.setReference(ref);

            if (rc.getProfils() != null) rc.getProfils().forEach(p -> p.setRenseignementClinique(rc));
            if (rc.getStades() != null) rc.getStades().forEach(s -> s.setRenseignementClinique(rc));

            if (dto.getRenseignementClinique().getProtocoles1s() != null) {
                rc.setProtocoles1s(dto.getRenseignementClinique().getProtocoles1s().stream()
                        .map(p1Dto -> {
                            Protocole1 p1 = mapper.toProtocole1(p1Dto);
                            p1.setRenseignementClinique(rc);
                            return p1;
                        }).toList());
            }

            if (dto.getRenseignementClinique().getProtocoles2s() != null) {
                rc.setProtocoles2s(dto.getRenseignementClinique().getProtocoles2s().stream()
                        .map(p2Dto -> {
                            Protocole2 p2 = mapper.toProtocole2(p2Dto);
                            p2.setRenseignementClinique(rc);
                            return p2;
                        }).toList());
            }

            if (dto.getRenseignementClinique().getProtocolesTheraps() != null) {
                rc.setProtocolesTheraps(dto.getRenseignementClinique().getProtocolesTheraps().stream()
                        .map(ptDto -> {
                            ProtocoleTherap pt = mapper.toProtocoleTherap(ptDto);
                            pt.setRenseignementClinique(rc);
                            return pt;
                        }).toList());
            }

            ref.getRenseignementsCliniques().add(rc);
        }

        // --- Motif ---
        if (dto.getMotif() != null) {
            Motif motif = mapper.toMotif(dto.getMotif());
            motif.setReference(ref);

            if (dto.getMotif().getMotifChangements() != null)
                motif.setMotifChangement(mapper.toMotifChangement(dto.getMotif().getMotifChangements()));

            if (dto.getMotif().getMotifAutres() != null) {
                MotifAutres ma = mapper.toMotifAutres(dto.getMotif().getMotifAutres());
                if (ma.getAutresMotif() == null) ma.setAutresMotif("");
                motif.setMotifAutre(ma);
            }

            if (dto.getMotif().getMotifServs() != null)
                motif.setMotifServ(mapper.toMotifServ(dto.getMotif().getMotifServs()));

            ref.getMotifs().add(motif);
        }

        // --- Sauvegarde ---
        return repository.save(ref);
    }



    @Transactional
    public Reference createReferenceByAssistant(ReferenceDto dto) {
        Reference ref = mapper.toReference(dto);

        // --- Utilisateur connecté ---
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth.getName();

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("Utilisateur connecté introuvable"));

        // --- Médecin destinataire ---
        if (dto.getCodeMedecin() != null && !dto.getCodeMedecin().isEmpty()) {
            Doctor medecinDest = doctorRepo.findByCodeDoctor(dto.getCodeMedecin())
                    .orElseThrow(() -> new RuntimeException("Médecin destinataire introuvable"));
            ref.setMedecin(medecinDest);
        }

        // --- Patient ---
        Patient patient = patientRepo.findByCodePatient(dto.getPatientId())
                .orElseThrow(() -> new RuntimeException("Patient introuvable"));
        ref.setPatient(patient);
        ref.setSite("");
        ref.setType("reference");

        // --- Assistant social auteur ---
        AssistantSocial assistant = assistantRepo.findByUtilisateur(user)
                .orElseThrow(() -> new RuntimeException("Assistant social introuvable"));

        Doctor doctorCreatePatient = patient.getDoctorCreate();

        if (doctorCreatePatient == null) {
            throw new RuntimeException("Le patient n’a pas de médecin créateur associé");
        }

        // Vérifier que l’assistant et le médecin créateur du patient sont dans le même hôpital
        if (!assistant.getHopital().getId().equals(doctorCreatePatient.getHopital().getId())) {
            throw new RuntimeException("L’assistant ne peut pas référencer un patient d’un autre hôpital");
        }

        ref.setValidation(false);
        ref.setEtat(false);
        ref.setMedecinAuteur(null);

        // 🔑 récupérer un proxy "managed" de l’assistant
        AssistantSocial managedAssistant = entityManager.getReference(
                AssistantSocial.class, assistant.getCodeAssistant()
        );

        ref.setAssistantSocial(managedAssistant);

        // --- Renseignements cliniques ---
        if (dto.getRenseignementClinique() != null) {
            RenseignementClinique rc = mapper.toRenseignementClinique(dto.getRenseignementClinique());
            rc.setReference(ref);

            if (rc.getProfils() != null) rc.getProfils().forEach(p -> p.setRenseignementClinique(rc));
            if (rc.getStades() != null) rc.getStades().forEach(s -> s.setRenseignementClinique(rc));

            if (dto.getRenseignementClinique().getProtocoles1s() != null) {
                rc.setProtocoles1s(dto.getRenseignementClinique().getProtocoles1s().stream()
                        .map(p1Dto -> {
                            Protocole1 p1 = mapper.toProtocole1(p1Dto);
                            p1.setRenseignementClinique(rc);
                            return p1;
                        }).toList());
            }

            if (dto.getRenseignementClinique().getProtocoles2s() != null) {
                rc.setProtocoles2s(dto.getRenseignementClinique().getProtocoles2s().stream()
                        .map(p2Dto -> {
                            Protocole2 p2 = mapper.toProtocole2(p2Dto);
                            p2.setRenseignementClinique(rc);
                            return p2;
                        }).toList());
            }

            if (dto.getRenseignementClinique().getProtocolesTheraps() != null) {
                rc.setProtocolesTheraps(dto.getRenseignementClinique().getProtocolesTheraps().stream()
                        .map(ptDto -> {
                            ProtocoleTherap pt = mapper.toProtocoleTherap(ptDto);
                            pt.setRenseignementClinique(rc);
                            return pt;
                        }).toList());
            }

            ref.getRenseignementsCliniques().add(rc);
        }

        // --- Motif ---
        if (dto.getMotif() != null) {
            Motif motif = mapper.toMotif(dto.getMotif());
            motif.setReference(ref);

            if (dto.getMotif().getMotifChangements() != null)
                motif.setMotifChangement(mapper.toMotifChangement(dto.getMotif().getMotifChangements()));

            if (dto.getMotif().getMotifAutres() != null) {
                MotifAutres ma = mapper.toMotifAutres(dto.getMotif().getMotifAutres());
                if (ma.getAutresMotif() == null) ma.setAutresMotif("");
                motif.setMotifAutre(ma);
            }

            if (dto.getMotif().getMotifServs() != null)
                motif.setMotifServ(mapper.toMotifServ(dto.getMotif().getMotifServs()));

            ref.getMotifs().add(motif);
        }

        // 🔹 Sauvegarde finale
        return repository.save(ref);
    }

    /**
     * Liste des références envoyées par le médecin connecté
     */
    public List<ReferenceDto> getReferencesEnvoyees() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication.getName();

        Doctor doctor = doctorRepo.findByUtilisateur_Username(username)
                .orElseThrow(() -> new RuntimeException("Médecin non trouvé pour cet utilisateur"));

        // Références envoyées directement par le médecin connecté
        List<Reference> refsDirectes = repository.findByMedecinAuteur_CodeDoctor(doctor.getCodeDoctor());

        // Références envoyées par un assistant mais que le médecin créateur du patient doit voir
        List<Reference> refsViaAssistant = repository.findByValidationFalse() // uniquement celles non validées
                .stream()
                .filter(ref -> ref.getPatient() != null && ref.getPatient().getDoctorCreate() != null)
                .filter(ref -> ref.getPatient().getDoctorCreate().getCodeDoctor().equals(doctor.getCodeDoctor()))
                .collect(Collectors.toList());

        // Fusionner les deux cas
        List<Reference> allRefs = new ArrayList<>();
        allRefs.addAll(refsDirectes);
        allRefs.addAll(refsViaAssistant);

        return allRefs.stream()
                .map(mapper::toReferenceDto)
                .collect(Collectors.toList());
    }



    public List<ReferenceDto> getReferencesRecues() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication.getName();

        Doctor doctor = doctorRepo.findByUtilisateur_Username(username)
                .orElseThrow(() -> new RuntimeException("Médecin non trouvé pour cet utilisateur"));

        return repository.findByMedecin_CodeDoctor(doctor.getCodeDoctor())
                .stream()
                .filter(ref -> Boolean.TRUE.equals(ref.getValidation()))

                .map(mapper::toReferenceDto)
                .collect(Collectors.toList());
    }



    @Transactional
    public Reference contreReference(Long referenceId) {
        // 🔹 Récupération de la référence
        Reference ref = repository.findById(referenceId)
                .orElseThrow(() -> new RuntimeException("Référence introuvable"));

        // 🔹 Récupération de l'utilisateur connecté
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String role = auth.getAuthorities().toString();
        String username = auth.getName();

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("Utilisateur connecté introuvable"));

        if (!role.contains("DOCTOR")) {
            throw new RuntimeException("Seul un médecin peut effectuer une contre-référence");
        }

        // 🔹 Récupération du médecin connecté
        Doctor medecinConnecte = doctorRepo.findByUtilisateur(user)
                .orElseThrow(() -> new RuntimeException("Médecin connecté introuvable"));

        // 🔹 Vérifier si c’est bien le médecin destinataire de la référence
        if (!ref.getMedecin().getCodeDoctor().equals(medecinConnecte.getCodeDoctor())) {
            throw new RuntimeException("Ce médecin n’est pas autorisé à contre-référencer cette référence");
        }

        // 🔹 Mettre à jour l'état (contre-référence validée)
        ref.setEtat(true);

        return repository.save(ref);
    }

    @Transactional
    public ReferenceValidationDto validationReference(Long referenceId) {
        Reference ref = repository.findById(referenceId)
                .orElseThrow(() -> new RuntimeException("Référence introuvable"));

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth.getName();

        Doctor medecinConnecte = doctorRepo.findByUtilisateur_Username(username)
                .orElseThrow(() -> new RuntimeException("Médecin connecté introuvable"));

        if (ref.getMedecinAuteur() != null &&
                !ref.getMedecinAuteur().getCodeDoctor().equals(medecinConnecte.getCodeDoctor())) {
            throw new RuntimeException("Ce médecin n’est pas autorisé à valider cette référence");
        }

        ref.setMedecinAuteur(medecinConnecte);
        if (ref.getDate() == null) {
            ref.setDate(LocalDateTime.now());
        }
        ref.setValidation(true);

        Reference saved = repository.save(ref);
        return mapper.toReferenceValidationDto(saved);
    }

   /* @Transactional
    public Reference validationReference(Long referenceId) {
        // 🔹 Récupération de la référence
        Reference ref = repository.findById(referenceId)
                .orElseThrow(() -> new RuntimeException("Référence introuvable"));

        // 🔹 Récupération de l'utilisateur connecté
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String role = auth.getAuthorities().toString();
        String username = auth.getName();

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("Utilisateur connecté introuvable"));

        // 🔹 Vérification du rôle
        if (!role.contains("DOCTOR")) {
            throw new RuntimeException("Seul un médecin peut valider une référence");
        }

        // 🔹 Récupération du médecin connecté
        Doctor medecinConnecte = doctorRepo.findByUtilisateur(user)
                .orElseThrow(() -> new RuntimeException("Médecin connecté introuvable"));

        // 🔹 Vérifier si c’est bien le médecin auteur (ou éventuellement destinataire selon logique)
        if (ref.getMedecinAuteur() != null && !ref.getMedecinAuteur().getCodeDoctor().equals(medecinConnecte.getCodeDoctor())) {
            throw new RuntimeException("Ce médecin n’est pas autorisé à valider cette référence");
        }

        // 🔹 Mettre à jour la référence
        ref.setMedecinAuteur(medecinConnecte);
        ref.setValidation(true);

        return repository.save(ref);
    }*/


    public List<ReferenceDto> findAll() {
        return repository.findAll().stream()
                .map(mapper::toReferenceDto)
                .collect(Collectors.toList());
    }

    public ReferenceDto findById(Long id) {
        return repository.findById(id)
                .map(mapper::toReferenceDto)
                .orElse(null);
    }

    public void deleteReference(Long id) {
        if (!repository.existsById(id)) {
            throw new EntityNotFoundException("Référence avec l'id " + id + " introuvable !");
        }
        repository.deleteById(id);
    }


    /**
     * Compter les références reçues non lues (etat = false)
     */
    public long countReferencesRecuesNonLues() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication.getName();

        Doctor doctor = doctorRepo.findByUtilisateur_Username(username)
                .orElseThrow(() -> new RuntimeException("Médecin non trouvé pour cet utilisateur"));

        return repository.findByMedecin_CodeDoctor(doctor.getCodeDoctor())
                .stream()
                .filter(ref -> Boolean.TRUE.equals(ref.getValidation()))
                .filter(ref -> ref.getEtat() != null && !ref.getEtat()) // etat = false => non lue
                .count();
    }

    /**
     * Compter les références envoyées (validation = true)
     */
    public long countReferencesEnvoyees() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication.getName();

        Doctor doctor = doctorRepo.findByUtilisateur_Username(username)
                .orElseThrow(() -> new RuntimeException("Médecin non trouvé pour cet utilisateur"));

        return repository.findByMedecinAuteur_CodeDoctor(doctor.getCodeDoctor())
                .stream()
                .filter(ref -> Boolean.TRUE.equals(ref.getValidation()))
                .filter(ref -> Boolean.FALSE.equals(ref.getEtat()))
                .filter(ref -> ref.getValidation() != null && ref.getValidation()) // validation = true
                .count();
    }

    public long countReferencesEnvoyeesParAssistant() {
        // Récupérer le doctor connecté
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication.getName();

        Doctor doctor = doctorRepo.findByUtilisateur_Username(username)
                .orElseThrow(() -> new RuntimeException("Médecin non trouvé pour cet utilisateur"));

        // Compter les références envoyées par un assistant pour les patients créés par ce doctor
        long count = repository.findByValidationFalse() // uniquement celles non validées
                .stream()
                .filter(ref -> ref.getPatient() != null
                        && ref.getPatient().getDoctorCreate() != null
                        && ref.getPatient().getDoctorCreate().getCodeDoctor().equals(doctor.getCodeDoctor())
                        && ref.getAssistantSocial() != null) // s'assurer que c'est un assistant qui l'a créé
                .count();

        return count;
    }

    @Transactional
    public Reference updateReference(Long id, ReferenceDto dto) {
        Reference ref = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Référence introuvable avec id " + id));

        // ✅ Mise à jour des champs simples
        if (dto.getActive() != null) ref.setActive(dto.getActive());
        if (dto.getDate() != null) ref.setDate(dto.getDate());
        if (dto.getEtat() != null) ref.setEtat(dto.getEtat());
        if (dto.getSite() != null) ref.setSite(dto.getSite());
        if (dto.getStatut() != null) ref.setStatut(dto.getStatut());
        if (dto.getType() != null) ref.setType(dto.getType());
        if (dto.getValidation() != null) ref.setValidation(dto.getValidation());

        // ✅ Patient (si changement de patient)
        if (dto.getPatientId() != null) {
            Patient patient = patientRepo.findByCodePatient(dto.getPatientId())
                    .orElseThrow(() -> new RuntimeException("Patient introuvable"));
            ref.setPatient(patient);
        }

        // ✅ Médecin destinataire
        if (dto.getCodeMedecin() != null) {
            Doctor medecinDest = doctorRepo.findByCodeDoctor(dto.getCodeMedecin())
                    .orElseThrow(() -> new RuntimeException("Médecin destinataire introuvable"));
            ref.setMedecin(medecinDest);
        }

        // ✅ Assistant (si mis à jour)
        if (dto.getCodeAssistant() != null) {
            AssistantSocial assistant = assistantRepo.findByCodeAssistant(dto.getCodeAssistant())
                    .orElseThrow(() -> new RuntimeException("Assistant introuvable"));
            ref.setAssistantSocial(assistant);
        }

        // ✅ Mise à jour du renseignement clinique (ici : on remplace complètement)
        ref.getRenseignementsCliniques().clear();
        if (dto.getRenseignementClinique() != null) {
            RenseignementClinique rc = mapper.toRenseignementClinique(dto.getRenseignementClinique());
            rc.setReference(ref);
            ref.getRenseignementsCliniques().add(rc);
        }

        // ✅ Mise à jour du motif (ici : on remplace complètement)
        ref.getMotifs().clear();
        if (dto.getMotif() != null) {
            Motif motif = mapper.toMotif(dto.getMotif());
            motif.setReference(ref);

            if (dto.getMotif().getMotifChangements() != null)
                motif.setMotifChangement(mapper.toMotifChangement(dto.getMotif().getMotifChangements()));

            if (dto.getMotif().getMotifAutres() != null) {
                MotifAutres ma = mapper.toMotifAutres(dto.getMotif().getMotifAutres());
                if (ma.getAutresMotif() == null) ma.setAutresMotif("");
                motif.setMotifAutre(ma);
            }

            if (dto.getMotif().getMotifServs() != null)
                motif.setMotifServ(mapper.toMotifServ(dto.getMotif().getMotifServs()));

            ref.getMotifs().add(motif);
        }

        // ✅ Sauvegarde
        return repository.save(ref);
    }


}
