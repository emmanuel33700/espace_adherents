package fr.espaceadh.utilitaire.model;

import java.time.OffsetDateTime;

public record Actualite(long id, String libelleActualite, OffsetDateTime dateCreation,
                       long idAdherent, String idAuthority) {
}
