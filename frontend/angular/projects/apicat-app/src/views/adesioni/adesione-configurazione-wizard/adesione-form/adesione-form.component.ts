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
 */
import { Component, Input, OnChanges, OnInit, SimpleChanges } from '@angular/core';
import { AbstractControl, FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';

import { TranslateModule } from '@ngx-translate/core';

import { Tools, COMPONENTS_IMPORTS } from '@linkit/components';
import { APP_COMPONENTS_IMPORTS } from '@app/components/components-imports';
import { MapperPipe } from '@app/lib/pipes/mapper.pipe';
import { OpenAPIService } from '@services/openAPI.service';
import { UtilService } from '@app/services/utils.service';
import { AuthenticationService } from '@app/services/authentication.service';

import { Grant } from '@app/model/grant';

import { map, of } from 'rxjs';

import { Servizio, Soggetto } from '../../adesione-details/adesioneUpdate';
import { idLogicoMancante, normalizzaIdLogico, validatoriIdLogico } from '../../id-logico';

import { Utente } from '@app/model/utente';
import { Profilo } from '@app/model/profilo';
import { opzioniSoggettoFruizione, soggettiDominioServizio$, soggettoFruizioneIniziale } from '../../soggetto-fruizione';

@Component({
    selector: 'app-adesione-form',
    templateUrl: './adesione-form.component.html',
    styleUrls: ['./adesione-form.component.scss'],
    standalone: true,
    imports: [
        ReactiveFormsModule,
        TranslateModule,
        ...COMPONENTS_IMPORTS,
        ...APP_COMPONENTS_IMPORTS,
        MapperPipe
    ]
})
export class AdesioneFormComponent implements OnInit, OnChanges {

    @Input() id: number = 0;
    @Input() adesione: any = null;
    @Input() servizio: any = null;
    @Input() config: any = null;
    @Input() grant: Grant | null = null;
    @Input() singleColumn: boolean = false;
    @Input() editable: boolean = false;

    /**
     * Issue 254 NEW LAYOUT (rev. 4.6): quando true, il bottone interno
     * "Modifica" (top-right) e` nascosto. Il parent controlla l'ingresso
     * in edit mode chiamando `onEdit(null)` via `@ViewChild`. Il bottone
     * di Save/Cancel in fondo (`<lnk-form-submit>`) resta attivo.
     * Default `false` = comportamento legacy (button interno visibile).
     */
    @Input() externalEditControl: boolean = false;
    
    model: string = 'adesioni';
    dataModel: any = null;

    helpContext: string = 'ADESIONE.FORM.POPOVER';

    isBozza: boolean = false;

    formGroup: FormGroup = new FormGroup({});
    
    isEdit: boolean = false;

    error: boolean = false;
    errorMsg: string = '';
    errors: any[] = [];
    
    saving: boolean = false;

    isWeb: boolean = false;

    debugMandatoryFields: boolean = false;

    limit: number = 500;

    initDataService: any = null;
    initDataOrganizzazione: any = null;
    initDataSoggetto: any = null;

    selectedOrganizzazione: any;

    disabled_id_soggetto: any = null;
    hideSoggettoDropdown: boolean = true;
    hideSoggettoInfo: boolean = true;
    elencoSoggetti: any[] = [];

    scelta_libera_organizzazione: boolean = false;

    generalConfig: any = Tools.Configurazione;

    profilo: Profilo | null = null;
    orgAppartenenzaUtente: any = null;
    id_servizio: any = null;

    updateMapper: string = '';

    constructor(
        private readonly fb: FormBuilder,
        private readonly apiService: OpenAPIService,
        private readonly authenticationService: AuthenticationService,
        private readonly utils: UtilService
    ) { }

    ngOnInit() {
        this.scelta_libera_organizzazione = this.generalConfig.adesione.scelta_libera_organizzazione;

        this.loadProfilo();
    }

    ngOnChanges(changes: SimpleChanges): void {
        if (changes.adesione) {
            this.dataModel = changes.adesione.currentValue;
            this.initForm();
            this.initDataForm(this.adesione);
        }
        if (changes.editable) {
            this.editable = changes.editable.currentValue;
            this.isEdit = false;
        }
    }

    loadProfilo() {
        this.profilo = this.authenticationService.getCurrentSession();
        const _ruolo: string | null = this.profilo?.utente.ruolo || null;
        const currentOrgId = this.authenticationService.getCurrentOrganization()?.id_organizzazione;

        if (this.scelta_libera_organizzazione) {
            // this._initOrganizzazioniSelect([]);
        } else {
            if (_ruolo === 'gestore' || !currentOrgId) {
                // this._initOrganizzazioniSelect([]);
            } else {
                this.loadOrganizzazione(currentOrgId);
            }
        }
    }

    _getSoggetti() {
        const id_organizzazione: any = this.formGroup.get('id_organizzazione')?.value;
        let options: any = { id_organizzazione: id_organizzazione, 'aderente': true };
        return this.apiService.getData('soggetti', options, this.limit, 'nome');
    }

    loadSoggetti() {
        const _abilitaSelezioneSoggetto = this.generalConfig?.adesione?.abilita_selezione_soggetto ?? false;

        // Servizio intermediato: soggetto = attuale dell'adesione o default del dominio, bloccato e
        // select nascosta (a prescindere da `abilita_selezione_soggetto`); solo il gestore sceglie.
        if (this.servizio?.fruizione) {
            const _soggReferenteDominio = soggettoFruizioneIniziale(this.servizio, this.adesione?.soggetto);
            this.elencoSoggetti = _soggReferenteDominio ? [_soggReferenteDominio] : [];
            if (_soggReferenteDominio?.id_soggetto) {
                this.formGroup.controls.id_soggetto.patchValue(_soggReferenteDominio.id_soggetto);
            }
            this.formGroup.controls.id_soggetto.disable();
            this.disabled_id_soggetto = _soggReferenteDominio?.id_soggetto ?? null;
            this.hideSoggettoDropdown = true;
            this.hideSoggettoInfo = this.hideSoggettoDropdown;
            this.formGroup.controls.id_soggetto.updateValueAndValidity();
            this.formGroup.updateValueAndValidity();
            this.abilitaSceltaSoggettoFruizione(this.adesione?.soggetto);
            return;
        }

        this._getSoggetti().subscribe({
            next: (result: any) => {
                this.elencoSoggetti = [...result];

                if (result.length == 1) {
                    this.hideSoggettoDropdown = true;
                    this.hideSoggettoInfo = true;
                } else {
                    // Non intermediato con soggetti multipli: la select e`
                    // mostrata solo se `abilita_selezione_soggetto`.
                    this.hideSoggettoDropdown = !(_abilitaSelezioneSoggetto && result.length > 1);
                    this.hideSoggettoInfo = this.hideSoggettoDropdown;
                    this.elencoSoggetti = [...result];
                    this.formGroup.controls.id_soggetto.patchValue(this.adesione.soggetto.id_soggetto)
                    this.formGroup.controls.id_soggetto.updateValueAndValidity()
                    this.formGroup.updateValueAndValidity();
                }
                },
            error: (error: any) => {
                Tools.OnError(error);
            }
        });
    }

    get f(): { [key: string]: AbstractControl } {
        return this.formGroup.controls;
    }

    /** Adesione salvata di un servizio multi-adesione senza identificativo logico. */
    get _idLogicoMancante(): boolean {
        return !!this.adesione?.id_adesione && idLogicoMancante({ ...this.adesione, servizio: this.servizio || this.adesione?.servizio });
    }

    fieldIsDisabled(field: string) {
        return this.editable && !this.isEdit;
    }

    initForm() {
        this.formGroup = this.fb.group({
            id_adesione: ['', [Validators.required]],
            id_servizio: ['', [Validators.required]],
            id_soggetto: ['', [Validators.required]],
            id_organizzazione: ['', [Validators.required]],
            stato: ['', []],
            data_creazione: ['', []],
            data_ultimo_aggiornamento: ['', []],
            utente_richiedente: ['', []],
            utente_ultimo_aggiornamento: ['', []],
            skip_collaudo: [false, []],
            id_logico: ['', validatoriIdLogico(false)],
            referente: [{ value: '', disabled: true}, []],
            soggetto_nome: ['', []],
        });
    }

    initDataForm(dataModel: any) {
        if (dataModel) {
            this.formGroup.patchValue({
                id_adesione: dataModel?.id_adesione,
                id_servizio: dataModel?.servizio?.id_servizio,
                id_soggetto: dataModel?.soggetto?.id_soggetto,
                id_organizzazione: dataModel?.soggetto?.organizzazione?.id_organizzazione,
                stato: dataModel?.stato,
                data_creazione: dataModel?.data_creazione,
                data_ultimo_aggiornamento: dataModel?.data_ultimo_aggiornamento,
                skip_collaudo: dataModel?.skip_collaudo,
                id_logico: dataModel?.id_logico,
                referente: dataModel?.referente,
                soggetto_nome: dataModel?.soggetto?.nome
            });
        }

        this.initDataService = dataModel?.servizio ? { label: `${dataModel.servizio.nome} v.${dataModel.servizio.versione}`, value: dataModel.servizio.id_servizio, item: dataModel.servizio } : null;
        this.initDataOrganizzazione = dataModel?.soggetto ? { label: dataModel.soggetto.organizzazione.nome, value: dataModel.soggetto.organizzazione.id_organizzazione, item: dataModel.soggetto.organizzazione } : null;
        this.initDataSoggetto = dataModel?.soggetto ? { label: dataModel.soggetto.nome, value: dataModel.soggetto.id_soggetto, item: dataModel.soggetto } : null;

        if (this.initDataOrganizzazione) { this.formGroup.get('id_organizzazione')?.disable(); }
        this.formGroup.get('soggetto_nome')?.disable();
        this.formGroup.get('id_organizzazione')?.updateValueAndValidity();
        this.formGroup.get('soggetto_nome')?.updateValueAndValidity();

        this.onChangeServizio(this.initDataService, true);

        this.loadSoggetti();
    }

    showMandatoryFields() {
        if (this.debugMandatoryFields) {
            this.utils._showMandatoryFields(this.formGroup);
        }
    }

    _prepareBodyUpdateAdesione(body: any) {
        const _newBody: any = {
            identificativo: {
                id_logico: normalizzaIdLogico(body.id_logico),
                id_soggetto: body.id_soggetto || this.disabled_id_soggetto,
                id_servizio: body.id_servizio || null,
                skip_collaudo: body.skip_collaudo || false
            }
        };
    
        if(this.id_servizio){
            _newBody.identificativo.id_servizio = this.servizio.id_servizio
        }
    
        _newBody.identificativo = this.utils._removeEmpty(_newBody.identificativo);
        return _newBody;
    }

    _onUpdate(id: string, body: any) {
        this.error = false;
        
        const _body = this._prepareBodyUpdateAdesione(body);
        console.log('_onUpdate', _body)
    
        this.saving = true;
        if (_body) {
            this.apiService.putElement(this.model, id, _body).subscribe({
                next: (response: any) => {
                    this.isEdit = false;
                    this.adesione = response;
                    this.id = this.adesione.id_adesione;
                    this.saving = false;
                },
                error: (error: any) => {
                    this.error = true;
                    this.errorMsg = this.utils.GetErrorMsg(error);
                    this.saving = false;
                }
            });
        } else {
            console.log('No difference');
        }
    }
    
    onSubmit(form: any, close: boolean = true) {
        if (this.isEdit && this.formGroup.valid) {
            this._onUpdate(this.adesione.id_adesione, form);
        }
    }

    onEdit(event: any) {
        this.initDataForm(this.adesione);

        this.isBozza = (this.adesione.stato === 'bozza');

        this.error = false;
        this.errorMsg = '';
        this.isEdit = true;
    }

    onCancelEdit() {
        this.error = false;
        this.errorMsg = '';
        this.isEdit = false;

        this.adesione = { ...this.dataModel };
        this.initDataForm(this.adesione);
    }

    canDownloadSchedaAdesioneMapper = (): boolean => {
        return this.authenticationService.canDownloadSchedaAdesione(this.adesione?.stato);
    }
    
    canEditMapper = (): boolean => {
        return this.authenticationService.canEdit('adesione', 'adesione', this.adesione?.stato, this.grant?.ruoli);
    }

    getSearchServizi() {
        return this.searchServizi.bind(this)
    }

    private searchServizi(term: string) {
        return this.apiService.getData('servizi', { q: term }, this.limit, 'nome').pipe(
            map((response: any) => response.map(
                (item: any) => (item.id_servizio) ? ({
                    label: `${item.nome} v.${item.versione}`,
                    value: item.id_servizio,
                    item: item
                }) : null
            ).filter((item: any) => item !== null))
        );
    }

    getSearchOrganizzazioni() {
        return this.searchOrganizzazioni.bind(this)
    }

    private searchOrganizzazioni(term: string) {
        const options: any = { q: term, 'soggetto_aderente' : true };
        return this.apiService.getData('organizzazioni', options, this.limit, 'nome').pipe(
            // tap((response: any) => console.log('ORGANIZZAZIONI: ', response)),
            map((response: any) => response.map(
                (item: any) => (item.id_organizzazione) ? ({
                    label: `${item.nome}`,
                    value: item.id_organizzazione,
                    item: item
                }) : null
            ).filter((item: any) => item !== null))
        );
    }

    getSearchSoggetti() {
        return this.searchSoggetti.bind(this)
    }

    private searchSoggetti(term: string) {
        const elencoSoggetti: any = this.elencoSoggetti.map((item: any) => {
                return {
                    label: `${item.nome}`,
                    value: item.id_soggetto,
                    item: item
                }
            });
        return of([ ...elencoSoggetti ]);
    }

    onChangeIdLogico(event: any) {
        this.showMandatoryFields();
    }

    onChangeSoggetto(event: any) {
        console.log('onChangeSoggetto', event)
    }

    /** Fruizione: il gestore sceglie il soggetto aderente fra quelli del dominio, se più di uno. */
    abilitaSceltaSoggettoFruizione(attuale: any | null) {
        const _servizio = this.servizio;
        if (!_servizio?.fruizione || !this.authenticationService.isGestore(this.grant?.ruoli)) { return; }
        soggettiDominioServizio$(this.apiService, _servizio.id_servizio).subscribe((list: any[]) => {
            const _opzioni = opzioniSoggettoFruizione(list, attuale);
            if (this.servizio !== _servizio || _opzioni.length <= 1) { return; }
            this.elencoSoggetti = _opzioni;
            this.hideSoggettoDropdown = false;
            this.hideSoggettoInfo = false;
            this.formGroup.controls.id_soggetto.enable();
            this.disabled_id_soggetto = null;
            this.formGroup.updateValueAndValidity();
        });
    }

    async onChangeServizio(event?: any, fromInit: boolean = false) {
        this.servizio = event.item;

        this.updateIdLogico();

        // Issue #347: per un'adesione ESISTENTE, in fase di inizializzazione
        // del form, l'organizzazione (fruitore) e` gia` quella dell'adesione ed
        // il campo e` in sola lettura. NON va ricalcolata: derivarla dall'org
        // di sessione dell'utente sovrascriveva org e soggetto mostrati in edit
        // (bug visibile con l'operatore API, la cui org differisce da quella
        // dell'adesione). Il ricalcolo resta attivo in creazione / cambio
        // servizio esplicito da parte dell'utente.
        const _skipOrg = fromInit && !!this.adesione?.id_adesione;
        if (!_skipOrg && this.bloccaOrganizzazioneIntermediato()) {
            this.showMandatoryFields();
            return;
        }
        if (!_skipOrg) {
            // L'organizzazione dell'adesione (fruitore) e` quella di sessione o
            // scelta dall'utente, tranne per i servizi intermediati.
            if (this.servizio && await this.isCurrentUserReferenteServizio(this.servizio)){
                this.formGroup.get('id_organizzazione')?.enable();
                this.formGroup.get('id_organizzazione')?.reset();
            } else {
                const currentOrgId = this.authenticationService.getCurrentOrganization()?.id_organizzazione;
                if (currentOrgId) {
                    this.loadOrganizzazione(currentOrgId);
                }
            }
        }

        this.showMandatoryFields();
    }

    /**
     * Servizio intermediato: organizzazione e soggetto aderente sono quelli del referente del dominio,
     * bloccati; i referenti si cercano in quell'organizzazione.
     */
    bloccaOrganizzazioneIntermediato(): boolean {
        const _soggetto = this.servizio?.fruizione ? this.servizio?.dominio?.soggetto_referente : null;
        const _org = _soggetto?.organizzazione;
        if (!_org?.id_organizzazione) { return false; }
        this.initDataOrganizzazione = { label: _org.nome, value: _org.id_organizzazione, item: _org };
        this.formGroup.patchValue({ id_organizzazione: _org.id_organizzazione });
        this.formGroup.get('id_organizzazione')?.disable();
        this.checkSoggetto({ item: _org });
        return true;
    }

    loadOrganizzazione(id: string) {
        const _options: any = { params: { id_organizzazione: `${id}` } };
        this.apiService.getList('soggetti', _options).subscribe({
            next: (response: any) => {
                this.orgAppartenenzaUtente = response.content[0];
        
                this.formGroup.get('id_organizzazione')?.disable();
                this.initDataOrganizzazione = this.orgAppartenenzaUtente ? { label: this.orgAppartenenzaUtente.nome, value: this.orgAppartenenzaUtente.id_organizzazione, item: this.orgAppartenenzaUtente } : null;

                setTimeout(() => {
                    this.formGroup.patchValue({id_organizzazione: this.orgAppartenenzaUtente.organizzazione.id_organizzazione});
                    this.checkSoggetto(this.orgAppartenenzaUtente);
                }, 10);
            },
            error: (error: any) => {
                Tools.OnError(error);
            }
        });
    }

    checkSoggetto(event: any) {
        if (event) {
            this.selectedOrganizzazione = event.item;
            this._getSoggetti().subscribe({
                next: (result: any) => {
                    const controls = this.formGroup.controls;
                    const _abilitaSelezioneSoggetto = this.generalConfig?.adesione?.abilita_selezione_soggetto ?? false;

                    if (this.servizio?.fruizione) {
                        // Servizio intermediato: soggetto = attuale dell'adesione o default del
                        // dominio, a prescindere da `abilita_selezione_soggetto`. Campo bloccato e
                        // select nascosta; solo il gestore sceglie fra i soggetti del dominio.
                        const _attuale = this.adesione?.id_adesione ? this.adesione?.soggetto : null;
                        const _soggReferenteDominio = soggettoFruizioneIniziale(this.servizio, _attuale);
                        if (_soggReferenteDominio?.id_soggetto) {
                            this.elencoSoggetti = [_soggReferenteDominio];
                            controls.id_soggetto.patchValue(_soggReferenteDominio.id_soggetto);
                            controls.soggetto_nome.patchValue(_soggReferenteDominio.nome);
                        } else {
                            controls.id_soggetto.patchValue(null);
                            controls.soggetto_nome.patchValue(null);
                        }
                        controls.referente.enable();
                        controls.id_soggetto.disable();
                        controls.id_soggetto.updateValueAndValidity();
                        controls.soggetto_nome.updateValueAndValidity();
                        this.disabled_id_soggetto = _soggReferenteDominio?.id_soggetto ?? null;
                        this.hideSoggettoDropdown = true;
                        this.abilitaSceltaSoggettoFruizione(_attuale);
                    } else if (result.length === 1) {
                        this.hideSoggettoDropdown = true;

                        let aux: Soggetto = {
                            aderente: result[0].aderente,
                            id_soggetto: result[0].id_soggetto,
                            nome: result[0].nome,
                            organizzazione: result[0].organizzazione,
                            referente: result[0].referente,
                        }
                        controls.id_soggetto.patchValue(aux.id_soggetto);
                        controls.soggetto_nome.patchValue(aux.nome);
                        controls.id_soggetto.disable();
                        controls.referente.enable();
                        this.disabled_id_soggetto = aux.id_soggetto;
                    } else {

                        this.elencoSoggetti = [...result];

                        // Non intermediato con soggetti multipli: la select e`
                        // selezionabile solo se `abilita_selezione_soggetto`; in ogni
                        // caso viene preselezionato il soggetto_default dell'org.
                        this.hideSoggettoDropdown = !(_abilitaSelezioneSoggetto && result.length > 1);

                        const _soggettoDefaultPresente = result.some((sog: any) => sog.id_soggetto === this.selectedOrganizzazione?.soggetto_default?.id_soggetto);
                        if (_soggettoDefaultPresente) {
                            controls.id_soggetto.patchValue(this.selectedOrganizzazione.soggetto_default.id_soggetto);
                            controls.soggetto_nome.patchValue(this.selectedOrganizzazione.soggetto_default.nome);
                        } else {
                            controls.id_soggetto.patchValue(null);
                            controls.soggetto_nome.patchValue(null);
                        }
                        controls.id_soggetto.updateValueAndValidity();
                        controls.soggetto_nome.updateValueAndValidity();
                        controls.referente.enable();
                        controls.id_soggetto.enable();
                        controls.referente.updateValueAndValidity();
                        controls.id_soggetto.updateValueAndValidity();
                        this.disabled_id_soggetto = null;
                    }

                    // Allinea la visibilita` readonly (`hideSoggettoInfo`) a
                    // quella del dropdown: `checkSoggetto` calcola
                    // `hideSoggettoDropdown` tenendo conto anche di
                    // `abilita_selezione_soggetto`, mentre `hideSoggettoInfo`
                    // era aggiornato solo da `loadSoggetti` (in base al numero
                    // di soggetti), causando divergenza in sola lettura.
                    this.hideSoggettoInfo = this.hideSoggettoDropdown;

                    controls.referente.patchValue(null);

                    this.formGroup.updateValueAndValidity();
                    this.showMandatoryFields();
                },
                error: (error: any) => {
                    console.log(error);
                }
            });
        
        } else {

            this.formGroup.controls.id_soggetto.setValue(null);
            this.formGroup.controls.referente.patchValue(null);
            this.formGroup.updateValueAndValidity();

            this.elencoSoggetti = [];
            this.hideSoggettoDropdown = true;
            this.hideSoggettoInfo = this.hideSoggettoDropdown;
        }
    }

    updateIdLogico() {
        if (this.servizio) {
            this.formGroup.get('id_logico')?.setValidators(validatoriIdLogico(!!this.servizio.multi_adesione));
            this.formGroup.get('id_logico')?.updateValueAndValidity();
        }
    }

    private async isCurrentUserReferenteServizio(servizio: Servizio){
        const referenti = await this.getReferentiServizio(servizio);
        return referenti.some(referente => referente.utente.id_utente === this.profilo?.utente.id_utente);
    }

    private async getReferentiServizio(servizio: Servizio):Promise<{utente: Utente, tipo: string}[]>{
        const result = await this.apiService.getList(`servizi/${servizio.id_servizio}/referenti`, {params: {tipo_referente: 'referente'}}).toPromise()
        return result.content;
    }

}
