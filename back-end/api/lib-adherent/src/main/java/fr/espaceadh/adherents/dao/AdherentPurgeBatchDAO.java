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

/**
 * Exécuter les méthodes dans cet ordre dans une même transaction.
 * Les étapes de purge RGPD retournent true si la requête aboutit, même sans ligne modifiée.
 */
public interface AdherentPurgeBatchDAO {

    /** Vide adh_a_supp puis y inscrit l'adhérent ciblé. Retourne false si celui-ci est introuvable. */
    public boolean identifierAdherentSupp(final long idAdh);

    public boolean identifierAdherentsSuppRGPD();

    public boolean deleteParticipationsGroupesDiffusion();

    public boolean deleteParticipationsEvenementsAdherents();

    /** Réattribue les documents à JA (382). */
    public boolean reaffecterDocuments();

    public boolean deleteRelationsAdherentsRepresentes();

    public boolean deleteRelationsAdherentsRepresentants();

    /** Supprime toutes les participations aux événements dont la date de fin est au plus le 31 août de l’année N-2. */
    public boolean deleteParticipationsEvenementsExpires();

    /** Supprime tous les événements dont la date de fin est au plus le 31 août de l’année N-2. */
    public boolean deleteEvenementsExpires();

    public boolean deleteAdhesions();

    public boolean deleteAdherents();
}
