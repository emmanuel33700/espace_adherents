package fr.espaceadh.utilitaire.controller;

import fr.espaceadh.utilitaire.model.Actualite;
import fr.espaceadh.utilitaire.model.ActualitePayload;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

public interface ActualiteApi {

    @Operation(summary = "Créer une actualité", tags = "Actualité",
            security = @SecurityRequirement(name = "oAuth"),
            responses = {
                @ApiResponse(responseCode = "201", description = "Actualité créée"),
                @ApiResponse(responseCode = "400", description = "Libellé invalide")
            })
    @RequestMapping(value = "/actualite/information", method = RequestMethod.POST,
            consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("isDansGroupe('ADHERENT')")
    ResponseEntity<Void> creerActualite(@Valid @RequestBody ActualitePayload payload);

    @Operation(summary = "Lister les actualités", tags = "Actualité",
            security = @SecurityRequirement(name = "oAuth"),
            responses = @ApiResponse(responseCode = "200", description = "Liste des actualités"))
    @RequestMapping(value = "/actualite/information", method = RequestMethod.GET,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("isDansGroupe('ADHERENT')")
    ResponseEntity<List<Actualite>> listerActualites();

    @Operation(summary = "Supprimer une actualité", tags = "Actualité",
            security = @SecurityRequirement(name = "oAuth"),
            responses = {
                @ApiResponse(responseCode = "204", description = "Actualité supprimée"),
                @ApiResponse(responseCode = "404", description = "Actualité introuvable")
            })
    @RequestMapping(value = "/actualite/information/{id}", method = RequestMethod.DELETE)
    @PreAuthorize("isDansGroupe('ADHERENT')")
    ResponseEntity<Void> supprimerActualite(@PathVariable("id") long id);
}
