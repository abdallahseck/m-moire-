package sn.uasz.referencement_PVVIH.dtos;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HopitalDto {
    private Long id;
    private Boolean active;
    private String nom;
    private String pays;
    private String ville;
}
