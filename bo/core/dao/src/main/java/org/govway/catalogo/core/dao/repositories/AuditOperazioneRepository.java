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

import java.util.Date;
import java.util.List;

import org.govway.catalogo.core.orm.entity.AuditOperazioneEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.support.JpaRepositoryImplementation;
import org.springframework.data.repository.query.Param;

public interface AuditOperazioneRepository extends JpaRepositoryImplementation<AuditOperazioneEntity, Long> {

	/**
	 * Identificativi delle righe registrate prima della data indicata, a blocchi: la pulizia del
	 * registro cancella una pagina alla volta.
	 */
	@Query("select a.id from AuditOperazioneEntity a where a.data < :limite order by a.id")
	List<Long> findIdByDataBefore(@Param("limite") Date limite, Pageable pageable);
}
