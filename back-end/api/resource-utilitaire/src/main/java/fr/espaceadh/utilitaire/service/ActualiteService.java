package fr.espaceadh.utilitaire.service;

import fr.espaceadh.utilitaire.model.Actualite;
import java.util.List;

public interface ActualiteService {

    void creerActualite(String libelleActualite, long idAdherent);

    List<Actualite> listerActualites();

    boolean supprimerActualite(long id);
}
