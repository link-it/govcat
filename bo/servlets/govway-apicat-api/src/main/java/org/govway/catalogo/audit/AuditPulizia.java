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
package org.govway.catalogo.audit;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

import org.govway.catalogo.core.services.AuditService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Pulizia del registro di audit (Issue 411): cancella le righe piu` vecchie di
 * {@code audit.conservazione_giorni} giorni. Con il valore di default (0) il registro non viene mai
 * ripulito dall'applicazione.
 *
 * Con piu` istanze dell'API la pulizia puo` girare in parallelo senza effetti collaterali: le
 * cancellazioni sono idempotenti.
 */
@Component
public class AuditPulizia {

	private static final Logger logger = LoggerFactory.getLogger(AuditPulizia.class);

	@Autowired
	private AuditService auditService;

	@Value("${audit.conservazione_giorni:0}")
	private int giorniConservazione;

	@Value("${audit.pulizia.dimensione_blocco:1000}")
	private int dimensioneBlocco;

	@Scheduled(cron = "${audit.pulizia.cron:0 30 3 * * *}")
	public void pulisci() {
		if(this.giorniConservazione <= 0) {
			logger.debug("Pulizia del registro di audit disattivata (audit.conservazione_giorni={})", this.giorniConservazione);
			return;
		}
		try {
			Date limite = Date.from(Instant.now().minus(this.giorniConservazione, ChronoUnit.DAYS));
			long cancellate = this.auditService.eliminaPrecedenti(limite, Math.max(1, this.dimensioneBlocco));
			logger.info("Pulizia del registro di audit completata: {} righe precedenti al {} cancellate", cancellate, limite);
		} catch(Exception e) {
			logger.error("Pulizia del registro di audit non riuscita: " + e.getMessage(), e);
		}
	}
}
