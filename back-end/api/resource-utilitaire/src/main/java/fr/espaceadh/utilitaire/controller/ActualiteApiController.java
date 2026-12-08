package fr.espaceadh.utilitaire.controller;

import fr.espaceadh.adherents.service.AdherentService;
import fr.espaceadh.utilitaire.model.Actualite;
import fr.espaceadh.utilitaire.model.ActualitePayload;
import fr.espaceadh.utilitaire.service.ActualiteService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ActualiteApiController implements ActualiteApi {

    private final ActualiteService actualiteService;
    private final AdherentService adherentService;

    public ActualiteApiController(ActualiteService actualiteService, AdherentService adherentService) {
        this.actualiteService = actualiteService;
        this.adherentService = adherentService;
    }

    @Override
    public ResponseEntity<Void> creerActualite(ActualitePayload payload) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        long idAdherent = adherentService.recupererAdherent(username).getId();
        actualiteService.creerActualite(payload.libelleActualite(), idAdherent);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @Override
    public ResponseEntity<List<Actualite>> listerActualites() {
        return ResponseEntity.ok(actualiteService.listerActualites());
    }

    @Override
    public ResponseEntity<Void> supprimerActualite(long id) {
        if (actualiteService.supprimerActualite(id)) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.notFound().build();
    }
}
