package fr.espaceadh.utilitaire.model;

import javax.validation.constraints.NotBlank;

public record ActualitePayload(@NotBlank String libelleActualite) {
}
