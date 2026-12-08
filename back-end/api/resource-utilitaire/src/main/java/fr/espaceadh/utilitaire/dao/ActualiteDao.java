package fr.espaceadh.utilitaire.dao;

import fr.espaceadh.utilitaire.model.Actualite;
import java.util.List;

public interface ActualiteDao {

    void creerActualite(String libelleActualite, long idAdherent);

    List<Actualite> listerActualites();

    boolean supprimerActualite(long id);
}
