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
package org.govway.catalogo.core.orm.entity;

import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "stati_adesione")
public class StatoAdesioneEntity {
	
    @Id
    @Column(name = "id")
    @GeneratedValue(generator = "seq_stati_adesione", strategy = GenerationType.SEQUENCE)
    @SequenceGenerator(name = "seq_stati_adesione", sequenceName = "seq_stati_adesione", allocationSize = 1)
	private Long id;

    @Column(nullable = false)
    private String uuid;

    @Column(nullable = false)
    private String stato;

    @Column(nullable = false)
	private Date data;
	@ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_utente", referencedColumnName = "id")
	private UtenteEntity utente;
	private String commento;

	/**
	 * Origine del cambio di stato: {@link OrigineOperazione#BATCH} se eseguito dalla configurazione
	 * automatica (per conto di {@link #utente}). Nullo nelle righe registrate prima della 2.5.2,
	 * che sono tutte cambi di stato fatti da un utente.
	 */
	@Enumerated(EnumType.STRING)
	@Column(name = "origine")
	private OrigineOperazione origine;

	@ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_adesione", referencedColumnName = "id")
	private AdesioneEntity adesione;

}
