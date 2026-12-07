package fr.espaceadh.utilitaire.dao;

import fr.espaceadh.utilitaire.model.Actualite;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import javax.sql.DataSource;
import org.springframework.jdbc.core.support.JdbcDaoSupport;
import org.springframework.stereotype.Repository;

@Repository
public class ActualiteDaoImpl extends JdbcDaoSupport implements ActualiteDao {

    private static final int ID_AUTHORITY = 1;
    private static final ZoneId FUSEAU_ACTUALITES = ZoneId.of("Europe/Paris");

    public ActualiteDaoImpl(DataSource dataSource) {
        setDataSource(dataSource);
    }

    @Override
    public void creerActualite(String libelleActualite, long idAdherent) {
        StringBuilder query = new StringBuilder();
        query.append("INSERT INTO public.t_information ");
        query.append("(id_information, information, fk_id_adherent, fk_id_type_authority, date_enregistrement) ");
        query.append("VALUES (nextval('public.seq_information'), ?, ?, ?, ?)");

        getJdbcTemplate().update(query.toString(), libelleActualite, idAdherent,
                ID_AUTHORITY, LocalDate.now(FUSEAU_ACTUALITES));
    }

    @Override
    public List<Actualite> listerActualites() {
        StringBuilder query = new StringBuilder();
        query.append("SELECT id_information, information, date_enregistrement, fk_id_adherent, fk_id_type_authority ");
        query.append("FROM public.t_information ");
        query.append("ORDER BY date_enregistrement DESC, id_information DESC ");
        query.append("LIMIT 1");

        return getJdbcTemplate().query(query.toString(), (rs, rowNum) -> {
                    LocalDate dateEnregistrement = rs.getObject("date_enregistrement", LocalDate.class);
                    return new Actualite(
                            rs.getLong("id_information"),
                            rs.getString("information"),
                            dateEnregistrement.atStartOfDay(FUSEAU_ACTUALITES).toOffsetDateTime(),
                            rs.getLong("fk_id_adherent"),
                            rs.getString("fk_id_type_authority"));
                });
    }

    @Override
    public boolean supprimerActualite(long id) {
        StringBuilder query = new StringBuilder();
        query.append("DELETE FROM public.t_information ");
        query.append("WHERE id_information = ?");

        return getJdbcTemplate().update(query.toString(), id) > 0;
    }
}
