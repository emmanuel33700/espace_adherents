/*
 * Copyright (C) 2021 emmanuel
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package fr.espaceadh.adherents.dao;

import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.support.JdbcDaoSupport;
import org.springframework.stereotype.Repository;

@Repository
public class AdherentPurgeBatchDAOImpl extends JdbcDaoSupport implements AdherentPurgeBatchDAO {

    @Autowired
    public AdherentPurgeBatchDAOImpl(DataSource dataSource) {
        this.setDataSource(dataSource);
    }

    private void viderTableAdhASupp() {
        StringBuilder query = new StringBuilder();
        query.append("TRUNCATE TABLE public.adh_a_supp");

        this.getJdbcTemplate().execute(query.toString());
    }

    @Override
    public boolean identifierAdherentSupp(final long idAdh) {
        viderTableAdhASupp();

        StringBuilder query = new StringBuilder();
        query.append("INSERT INTO public.adh_a_supp ");
        query.append("    (id_adherents, nom, premon, code_postal, ville, date_enregistrement, civilite, libelle_annee) ");
        query.append("SELECT DISTINCT a.id_adherents, a.nom, a.premon, a.code_postal, a.ville, ");
        query.append("    a.date_enregistrement, a.civilite, COALESCE(an.libelle_annee, 'NA') ");
        query.append("FROM public.t_adherents a ");
        query.append("LEFT JOIN public.t_adhesions h ");
        query.append("    ON h.fk_id_adherents = a.id_adherents ");
        query.append("LEFT JOIN public.i_annee_adhesion an ");
        query.append("    ON an.id_annee_adhesion = h.fk_id_annee_adhesions ");
        query.append("WHERE a.id_adherents = ?");

        return this.getJdbcTemplate().update(query.toString(), idAdh) > 0;
    }

    @Override
    public boolean identifierAdherentsSuppRGPD() {
        viderTableAdhASupp();

        StringBuilder queryAnnee = new StringBuilder();
        queryAnnee.append("SELECT id_annee_adhesion ");
        queryAnnee.append("FROM public.i_annee_adhesion ");
        queryAnnee.append("WHERE annee_courante");

        Integer annee = this.getJdbcTemplate().queryForObject(queryAnnee.toString(), Integer.class);
        if (annee == null) {
            throw new IllegalStateException("Année d'adhésion courante invalide");
        }

        StringBuilder query = new StringBuilder();
        query.append("INSERT INTO public.adh_a_supp ");
        query.append("    (id_adherents, nom, premon, code_postal, ville, date_enregistrement, civilite, libelle_annee) ");
        query.append("SELECT a.id_adherents, a.nom, a.premon, a.code_postal, a.ville, ");
        query.append("    a.date_enregistrement, a.civilite, an.libelle_annee ");
        query.append("FROM public.t_adherents a ");
        query.append("JOIN public.t_adhesions h ");
        query.append("    ON h.fk_id_adherents = a.id_adherents ");
        query.append("JOIN public.i_annee_adhesion an ");
        query.append("    ON an.id_annee_adhesion = h.fk_id_annee_adhesions ");
        query.append("WHERE NOT EXISTS ( ");
        query.append("    SELECT 1 ");
        query.append("    FROM public.t_adhesions r ");
        query.append("    WHERE r.fk_id_adherents = a.id_adherents ");
        query.append("        AND r.fk_id_annee_adhesions IN (?, ?) ");
        query.append(") ");
        query.append("UNION ");
        query.append("SELECT a.id_adherents, a.nom, a.premon, a.code_postal, a.ville, ");
        query.append("    a.date_enregistrement, a.civilite, 'NA' ");
        query.append("FROM public.t_adherents a ");
        query.append("WHERE a.date_enregistrement < make_date(EXTRACT(YEAR FROM CURRENT_DATE)::int, 9, 30) ");
        query.append("    AND NOT EXISTS ( ");
        query.append("        SELECT 1 ");
        query.append("        FROM public.t_adhesions h ");
        query.append("        WHERE h.fk_id_adherents = a.id_adherents ");
        query.append("    )");

        this.getJdbcTemplate().update(query.toString(), annee, annee - 1);
        return true;
    }

    @Override
    public boolean deleteParticipationsGroupesDiffusion() {
        StringBuilder query = new StringBuilder();
        query.append("DELETE FROM r_groupe_diffusion_adherents ");
        query.append("USING public.adh_a_supp ");
        query.append("WHERE r_groupe_diffusion_adherents.pk_id_adherent = ADH_A_SUPP.id_adherents");

        this.getJdbcTemplate().update(query.toString());
        return true;
    }

    @Override
    public boolean deleteParticipationsEvenementsAdherents() {
        StringBuilder query = new StringBuilder();
        query.append("DELETE FROM r_adh_evenement ");
        query.append("USING public.adh_a_supp ");
        query.append("WHERE r_adh_evenement.fk_id_adherent = ADH_A_SUPP.id_adherents");

        this.getJdbcTemplate().update(query.toString());
        return true;
    }

    @Override
    public boolean reaffecterDocuments() {
        StringBuilder query = new StringBuilder();
        query.append("UPDATE public.t_share_docs ");
        query.append("SET fk_id_user_created = 382 ");
        query.append("WHERE fk_id_user_created IN ( ");
        query.append("    SELECT id_adherents ");
        query.append("    FROM public.adh_a_supp ");
        query.append(")");

        this.getJdbcTemplate().update(query.toString());
        return true;
    }

    @Override
    public boolean deleteRelationsAdherentsRepresentes() {
        StringBuilder query = new StringBuilder();
        query.append("DELETE FROM r_relation_adherent ");
        query.append("USING public.adh_a_supp ");
        query.append("WHERE r_relation_adherent.fk_id_adherent_represente = ADH_A_SUPP.id_adherents");

        this.getJdbcTemplate().update(query.toString());
        return true;
    }

    @Override
    public boolean deleteRelationsAdherentsRepresentants() {
        StringBuilder query = new StringBuilder();
        query.append("DELETE FROM r_relation_adherent ");
        query.append("USING public.adh_a_supp ");
        query.append("WHERE r_relation_adherent.fk_id_adherent_representant = ADH_A_SUPP.id_adherents");

        this.getJdbcTemplate().update(query.toString());
        return true;
    }

    @Override
    public boolean deleteParticipationsEvenementsExpires() {
        StringBuilder query = new StringBuilder();
        query.append("DELETE FROM r_adh_evenement ");
        query.append("WHERE r_adh_evenement.fk_id_evenement IN ( ");
        query.append("    SELECT id_evenement ");
        query.append("    FROM t_evenement ");
        query.append("    WHERE date_fin <= make_date(EXTRACT(YEAR FROM CURRENT_DATE)::int - 1, 8, 31) ");
        query.append(")");

        this.getJdbcTemplate().update(query.toString());
        return true;
    }

    @Override
    public boolean deleteEvenementsExpires() {
        StringBuilder query = new StringBuilder();
        query.append("DELETE FROM public.t_evenement ");
        query.append("WHERE date_fin <= make_date(EXTRACT(YEAR FROM CURRENT_DATE)::int - 1, 8, 31)");

        this.getJdbcTemplate().update(query.toString());
        return true;
    }

    @Override
    public boolean deleteAdhesions() {
        StringBuilder query = new StringBuilder();
        query.append("DELETE FROM public.t_adhesions ");
        query.append("USING public.adh_a_supp ");
        query.append("WHERE t_adhesions.fk_id_adherents = ADH_A_SUPP.id_adherents");

        this.getJdbcTemplate().update(query.toString());
        return true;
    }

    @Override
    public boolean deleteAdherents() {
        StringBuilder query = new StringBuilder();
        query.append("DELETE FROM public.t_adherents ");
        query.append("USING public.adh_a_supp ");
        query.append("WHERE t_adherents.id_adherents = ADH_A_SUPP.id_adherents");

        this.getJdbcTemplate().update(query.toString());
        return true;
    }
}
