/*
 * GovCat - GovWay API Catalogue
 * https://github.com/link-it/govcat
 *
 * Copyright (c) 2021-2026 Link.it srl (https://link.it).
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License version 3, as published by
 * the Free Software Foundation.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package org.govway.catalogo.core.dao.repositories;

import java.util.Collection;
import java.util.List;

import org.govway.catalogo.core.orm.entity.ApiEntity;
import org.govway.catalogo.core.orm.entity.DominioEntity;
import org.govway.catalogo.core.orm.entity.SoggettoEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.support.JpaRepositoryImplementation;

public interface ApiRepository extends JpaRepositoryImplementation<ApiEntity, Long> {

    // Esistenza di api associate al servizio (relazione ManyToMany) senza materializzare la collezione.
    // Usata da ServizioService.isEliminabile.
    @Query(value = "SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END FROM ApiEntity a JOIN a.servizi s WHERE s.id = ?1")
    public boolean existsByServizioId(Long idServizio);


    // Numero di api dei servizi del dominio associate al soggetto (Issue 479)
    @Query(value = "SELECT COUNT(DISTINCT a) FROM ApiEntity a JOIN a.servizi s WHERE s.dominio = ?1 AND a.soggetto = ?2")
    public long countByDominioAndSoggetto(DominioEntity dominio, SoggettoEntity soggetto);

    // Api dei servizi del dominio con un soggetto diverso da quelli indicati, a pagine ordinate per id a partire
    // dall'id indicato (escluso): la paginazione per chiave resta corretta anche se le api lette vengono modificate
    @Query(value = "SELECT DISTINCT a FROM ApiEntity a JOIN a.servizi s WHERE s.dominio = ?1 AND a.soggetto NOT IN ?2 AND a.id > ?3 ORDER BY a.id")
    public List<ApiEntity> findByDominioAndSoggettoNotIn(DominioEntity dominio, Collection<SoggettoEntity> soggetti, Long idDa, Pageable pageable);

    // Api con la proprieta` custom indicata valorizzata con il valore indicato (es. identificativo dell'e-service PDND)
    @Query(value = "SELECT DISTINCT e.api FROM EstensioneApiEntity e WHERE e.nome = ?1 AND e.valore = ?2")
    public List<ApiEntity> findByEstensione(String nome, String valore, Pageable pageable);
}
