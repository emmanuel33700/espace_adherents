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
package fr.espaceadh.adherents.service;

import fr.espaceadh.adherents.dao.AdherentPurgeBatchDAO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AdherentPurgeBatchServiceImpl implements AdherentPurgeBatchService {

    private final AdherentPurgeBatchDAO dao;

    @Autowired
    public AdherentPurgeBatchServiceImpl(AdherentPurgeBatchDAO dao) {
        this.dao = dao;
    }

    @Override
    public boolean identifierAdherentSuppRGPD() {
        return dao.identifierAdherentSuppRGPD();
    }

    @Override
    public boolean purgeRGPD() {
        identifierAdherentSuppRGPD();
        dao.identifierAdherentsSuppRGPD();
        dao.deleteParticipationsGroupesDiffusion();
        dao.deleteParticipationsEvenementsAdherents();
        dao.reaffecterDocuments();
        dao.deleteRelationsAdherentsRepresentes();
        dao.deleteRelationsAdherentsRepresentants();
        dao.deleteParticipationsEvenementsExpires();
        dao.deleteEvenementsExpires();
        dao.deleteAdhesions();
        dao.deleteAdherents();
        return true;
    }
}
