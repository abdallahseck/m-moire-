package sn.uasz.referencement_PVVIH.entities;

import com.fasterxml.jackson.annotation.*;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
@JsonIdentityInfo(generator = ObjectIdGenerators.PropertyGenerator.class, property = "id")

@Entity
@Table(name = "reference")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Reference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Boolean active;
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime date;


    @Column(nullable = false)
    private String site;

    private String statut;

    @Column(nullable = false)
    private String type;

    private Boolean etat;
    private Boolean validation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JsonManagedReference
    @JoinColumn(name = "assistant", referencedColumnName = "code_assistant")
    private AssistantSocial assistantSocial;



    @ManyToOne
    @JoinColumn(name = "expediteur", referencedColumnName = "code_doctor")
    private Doctor medecinAuteur;

    @ManyToOne
    @JoinColumn(name = "destinataire", referencedColumnName = "code_doctor")
    private Doctor medecin;

    @ManyToOne
    @JoinColumn(name = "patient", referencedColumnName = "code_patient")
    private Patient patient;
    @Builder.Default
    @OneToMany(mappedBy = "reference", cascade = CascadeType.ALL, orphanRemoval = true)

    private List<RenseignementClinique> renseignementsCliniques = new ArrayList<>();

    @Builder.Default
    @OneToMany(mappedBy = "reference", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference
    private List<Motif> motifs = new ArrayList<>();



}
