package fr.espaceadh.utilitaire.model;

import jakarta.validation.constraints.NotBlank;

public record ActualitePayload(@NotBlank String libelleActualite) {
}
