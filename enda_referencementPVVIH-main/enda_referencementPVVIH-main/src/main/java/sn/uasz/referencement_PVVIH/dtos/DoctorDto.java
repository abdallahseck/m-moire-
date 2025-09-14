package sn.uasz.referencement_PVVIH.dtos;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DoctorDto {

    private String codeDoctor;
    private String email;
    private String fonction;
    private String lieuExercice;
    private String pseudo;
    private String telephone;
    private Long hopitalId;
    private Long utilisateurId;
    private String nomUtilisateur;
    private String prenomUtilisateur;
    private String nationaliteUtilisateur;


    private String sexe;                 // si tu veux l'ajouter depuis User
    private String statutMatrimoniale;
}