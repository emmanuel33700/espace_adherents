package fr.espaceadh.utilitaire.service;

import fr.espaceadh.utilitaire.dao.ActualiteDao;
import fr.espaceadh.utilitaire.model.Actualite;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ActualiteServiceImpl implements ActualiteService {

    private final ActualiteDao actualiteDao;

    public ActualiteServiceImpl(ActualiteDao actualiteDao) {
        this.actualiteDao = actualiteDao;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void creerActualite(String libelleActualite, long idAdherent) {
        actualiteDao.creerActualite(libelleActualite, idAdherent);
    }

    @Override
    public List<Actualite> listerActualites() {
        return actualiteDao.listerActualites();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean supprimerActualite(long id) {
        return actualiteDao.supprimerActualite(id);
    }
}
