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
import { Component, OnInit, ViewChild, ChangeDetectorRef, DestroyRef, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HttpContext } from '@angular/common/http';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';

import { TranslateService } from '@ngx-translate/core';
import { BsModalService } from 'ngx-bootstrap/modal';

import { ConfigService, MenuAction, Tools, COMPONENTS_IMPORTS } from '@linkit/components';
import { MarkdownModule } from 'ngx-markdown';
import { LnkCollapsibleTextComponent } from '@app/components/lnk-ui/collapsible-text/collapsible-text.component';

import { ServizioDisclaimer, ServizioDisclaimerSeverity, normalizeServizioDisclaimers } from '../servizio-disclaimers';
import { EsitoVerificaServizio, apiDaCompletare, apiSezioneDaCompletare, esitoDellAmbiente, sezioneDaCompletare, transizioneDaVerificare } from '../servizio-verifica-stato';
import { DISABLE_GLOBAL_EXCEPTION_HANDLING } from '@app/lib/interceptors/error.interceptor';

// Riferimenti stabili per l'input del substepper (evita ricalcoli a ogni change detection)
const SUBSTEP_COMPILAZIONE: string[] = ['in_compilazione'];
const NESSUN_SUBSTEP: string[] = [];

import { MonitorDropdwnComponent } from '../components/monitor-dropdown/monitor-dropdown.component';
import { AllegatiDialogComponent } from '@app/components/allegati-dialog/allegati-dialog.component';
import { ServizioAllegatoAddFormComponent } from './servizio-allegato-add-form/servizio-allegato-add-form.component';
import { LnkButtonComponent } from '@app/components/lnk-ui/button/button.component';
import { ModalGroupChoiceComponent } from '@app/components/modal-group-choice/modal-group-choice.component';
import { TipologiaAllegatoEnum } from '@app/model/tipologiaAllegatoEnum';
import { OpenAPIService } from '@app/services/openAPI.service';
import { UtilService } from '@app/services/utils.service';
import { AuthenticationService } from '@app/services/authentication.service';

import { Grant } from '@app/model/grant';
import { CommonModule } from '@angular/common';

import { Subject, forkJoin, of } from 'rxjs';
import { catchError, debounceTime, map, switchMap } from 'rxjs/operators';

import { WorkflowComponent } from '@app/components/workflow/workflow.component';
import { ErrorViewComponent } from '@app/components/error-view/error-view.component';
import { HttpImgSrcPipe } from '@app/lib/pipes/http-img-src.pipe';
import { WizardFasiBarComponent } from '@app/components/wizard/wizard-fasi-bar/wizard-fasi-bar.component';
import { WizardSubstepperComponent } from '@app/components/wizard/wizard-substepper/wizard-substepper.component';
import { chiavePrefissoRifiuto, WizardRifiuto, WizardRifiutoFormComponent } from '@app/components/wizard/wizard-rifiuto-form/wizard-rifiuto-form.component';
import { StepWizardItem } from '@app/components/wizard/wizard-step-bar/wizard-step-bar.component';
import { ServizioInfoFormComponent } from './servizio-info-form/servizio-info-form.component';
import { ReferenteAddFormComponent } from '@app/components/referente-add-form/referente-add-form.component';
import { RATE_LIMITING_PERIODI, RATE_LIMITING_PERIODO_LABEL, RateLimiting, RateLimitingPeriodo, rateLimitingApplicabile } from '../rate-limiting';
import { RATE_LIMITING_MOCK_API, quoteMock, rateLimitingMockAttivo } from '../rate-limiting.mock';
import { ServizioApiDetailsComponent } from '@app/views/servizi/servizio-api-details/servizio-api-details.component';
import { ServizioApiEditComponent } from '@app/views/servizi/servizio-api-edit/servizio-api-edit.component';

import {
    STEP_WIZARD_SERVIZIO_FALLBACK,
    STEP_WIZARD_COLLAUDO_SERVIZIO,
    STEP_WIZARD_PRODUZIONE_SERVIZIO,
    WORKFLOW_STATI_SERVIZIO,
    nomeApiDaServizio
} from './servizio-wizard.config';
import { LocaleNumberPipe } from '@app/pipes/locale-number.pipe';
import { LnkReferenteCardComponent } from '@app/components/lnk-ui/referente-card/referente-card.component';
import { motivoNonEliminabile } from '../servizio-non-eliminabile';
import { etichettaVisibilitaServizio } from '../servizio-visibilita';
import { gestioneServizioVisibile } from '../gestione-servizio';

declare const saveAs: any;

/**
 * Wizard a fasi del workflow servizio (Parte B, skeleton).
 *
 * Presenta il workflow del servizio (fasi Collaudo/Produzione) come step-bar,
 * riusando `WizardFasiBarComponent` (senza modificarlo) e l'esistente
 * `<ui-workflow>` per le transizioni di stato (`PUT /servizi/:id/stato`).
 * La configurazione delle fasi arriva da `Tools.Configurazione.servizio.step_wizard`
 * se presente, altrimenti dal MOCK frontend (`STEP_WIZARD_SERVIZIO_FALLBACK`).
 *
 * Isolato: nuova rotta `servizi/:id/wizard`, non sostituisce `servizio-details`.
 */
@Component({
    selector: 'app-servizio-workflow-wizard',
    templateUrl: 'servizio-workflow-wizard.component.html',
    styleUrls: ['servizio-workflow-wizard.component.scss'],
    standalone: true,
    imports: [LocaleNumberPipe, 
        CommonModule,
        LnkReferenteCardComponent,
        RouterModule,
        ...COMPONENTS_IMPORTS,
        WorkflowComponent,
        ErrorViewComponent,
        WizardFasiBarComponent,
        WizardSubstepperComponent,
        WizardRifiutoFormComponent,
        ServizioInfoFormComponent,
        ReferenteAddFormComponent,
        ServizioAllegatoAddFormComponent,
        LnkButtonComponent,
        ServizioApiDetailsComponent,
        ServizioApiEditComponent,
        MarkdownModule,
        LnkCollapsibleTextComponent,
        MonitorDropdwnComponent,
        HttpImgSrcPipe
    ]
})
export class ServizioWorkflowWizardComponent implements OnInit {
    static readonly Name = 'ServizioWorkflowWizardComponent';
    readonly model: string = 'servizi';

    Tools = Tools;

    id: string | null = null;
    data: any = null;
    config: any = null;
    // Getter: la configurazione puo` non essere ancora caricata alla creazione del componente (reload/link diretto).
    get generalConfig(): any { return Tools.Configurazione || null; }
    _grant: Grant | null = null;

    _spin: boolean = true;
    _changingStatus: boolean = false;
    /** Form di rifiuto della richiesta aperta nel sotto-step "In approvazione". */
    _rifiutoOpen: boolean = false;
    _rifiutoErrore: string = '';
    _updateData: string = '';

    _error: boolean = false;
    _errorMsg: string = '';
    _errors: any[] = [];
    /** Errore di cambio stato: mostrato sotto i pulsanti di cambio stato del sotto-step attivo. */
    _errorFromStatus: boolean = false;
    // L'errore mostrato viene da un tentativo di cambio stato: una modifica ai dati lo rende superato
    private _erroreCambioStato: boolean = false;

    private readonly _cdr = inject(ChangeDetectorRef);
    private readonly _destroyRef = inject(DestroyRef);

    // Verifica dei dati (check-dati) per la transizione che l'utente puo` fare
    _verifica: EsitoVerificaServizio | null = null;
    private readonly _verificaTrigger$ = new Subject<void>();

    stepWizard: StepWizardItem[] = [];
    stepWizardCollaudo: StepWizardItem[] = [];
    stepWizardProduzione: StepWizardItem[] = [];
    workflowStati: string[] = WORKFLOW_STATI_SERVIZIO;
    _selectedFase: string | null = null;

    // Sezioni collassabili della FASE 1 (parità wizard adesioni).
    _phaseSectionOpen: { [k: string]: boolean } = {
        info_generali: true,
        referenti: false,
        allegati: false,
        gruppi: false,
        // API e' ora una sezione di FASE 1 (accordion): parte chiusa.
        api: false
    };
    // Fase richiesta via query param (?fase=api), es. dopo la creazione.
    _requestedFase: string | null = null;
    // API da mostrare (?api=), es. dal registro operazioni; i sub-step da aprire per mostrarla
    _apiRichiesta: string | null = null;
    _substepApertiDaLink: string[] = [];

    /** True quando è aperto il form embedded di creazione API in FASE 1. */
    _createApiOpen: boolean = false;
    /** Id API aperta inline (embedded) in FASE 1, o null. */
    _editApiId: string | null = null;
    /** Pannello API inline aperto in modifica (true) o in sola lettura (false). */
    _editApiStartEdit: boolean = false;
    /** Id API di cui si stanno configurando i settaggi per ambiente inline. */
    _configApiId: string | null = null;
    /** Pannello settaggi per ambiente aperto in modifica (true) o sola lettura (false). */
    _configApiStartEdit: boolean = false;
    /** Tab da mostrare nel pannello API inline: `info_generali` (matita) o
     *  l'ambiente `collaudo`/`produzione` (Configura). */
    _configApiTab: string | null = null;

    @ViewChild('infoFormRef') infoFormRef?: ServizioInfoFormComponent;

    apiUrl: string = '';
    hideVersions: boolean = false;
    /** Pulsante "vista classica": nascosto di default, abilitabile da
     *  app-config (`AppConfig.Services.showOpenClassic`). */
    _showOpenClassic: boolean = false;
    _downloading: boolean = false;

    // Azioni della top-area (app-monitor-dropdown), come in servizio-details.
    _showExternalOtherActions: boolean = true;
    _otherActions: MenuAction[] = [
        new MenuAction({ type: 'menu', title: 'APP.MENU.JoinService', icon: 'display', subTitle: '', action: 'join_service', enabled: true }),
        new MenuAction({
            type: 'submenu', title: 'APP.MENU.eServiceDescriptor', icon: 'download', subTitle: '', action: 'download_service', enabled: true,
            submenus: [
                new MenuAction({ type: 'submenu', title: 'APP.MENU.DownloadeServiceDescriptorZip', icon: 'file-zip', subTitle: '', action: 'download_service', enabled: true }),
                new MenuAction({ type: 'menu', title: 'APP.MENU.DownloadeServiceDescriptorCsv', icon: 'filetype-csv', subTitle: '', action: 'download_service_extended', enabled: true })
            ]
        }),
        new MenuAction({ type: 'divider', title: '', enabled: true })
    ];
    /** Ultime voci del menu: l'eliminazione del servizio, separata dalle altre. */
    _bottomActions: MenuAction[] = [];

    // Referenti (gestione inline, pattern wizard adesioni).
    servizioReferenti: any[] = [];
    dominioReferenti: any[] = [];
    _referentGroupOpen: { [k: string]: boolean } = { servizio: true, dominio: false };
    _addReferentOpen: boolean = false;
    _idDominioEsterno: string | null = null;

    // Allegati (gestione inline; upload/edit via AllegatiDialogComponent).
    serviceAllegati: any[] = [];
    _allegatiConfig: any = null;
    _showAllAttachments: boolean = false;
    _downloadings: boolean[] = [];
    _addAllegatoOpen: boolean = false;

    // Gruppi (gestione inline; scelta via ModalGroupChoiceComponent).
    servizioGruppi: any[] = [];

    // API del servizio (erogazione per ambiente collaudo/produzione).
    servizioApiList: any[] = [];
    /** True dopo il primo caricamento della lista API (evita di disabilitare
     *  Collaudo prima di conoscere il numero di API). */
    _apiListLoaded: boolean = false;

    /**
     * Issue 352: disclaimer del servizio caricati da GET /servizi/{id}/disclaimers.
     * Mostrati come banner ambientale nel sub-step attivo di Collaudo/Produzione
     * (contesto) e come banner generale. La lista puo` essere vuota (stato
     * normale). I disclaimer con `profilo`/`nome_gruppo` sono esclusi dal banner
     * ambientale (destinati al rendering accanto alla riga API / al gruppo di
     * custom properties).
     */
    _disclaimers: ServizioDisclaimer[] = [];

    breadcrumbs: any[] = [
        { label: 'APP.TITLE.Services', url: '/servizi', type: 'link', iconBs: 'grid-3x3-gap' },
        { label: '...', url: '', type: 'link' }
    ];

    constructor(
        public route: ActivatedRoute,
        private readonly router: Router,
        private readonly translate: TranslateService,
        private readonly configService: ConfigService,
        private readonly modalService: BsModalService,
        private readonly apiService: OpenAPIService,
        private readonly utils: UtilService,
        private readonly authenticationService: AuthenticationService
    ) {
        this.apiUrl = this.configService.getConfiguration()?.AppConfig?.GOVAPI?.HOST || '';
        this.hideVersions = this.configService.getConfiguration()?.AppConfig?.Services?.hideVersions || false;
        this._showOpenClassic = this.configService.getConfiguration()?.AppConfig?.Services?.showOpenClassic === true;
        this._rateLimitingMock = rateLimitingMockAttivo(this.configService.getConfiguration());
    }

    ngOnInit() {
        // Le pagine collegate (comunicazioni, registro, ...) aperte dalla gestione tornano alla gestione
        localStorage.setItem('SERVIZI_VIEW', 'FALSE');
        // Una sola verifica per raffica di ricaricamenti (referenti, API, cambio stato)
        this._verificaTrigger$.pipe(
            debounceTime(300),
            switchMap(() => this._verificaCambioStato()),
            takeUntilDestroyed(this._destroyRef)
        ).subscribe((esito: EsitoVerificaServizio | null) => { this._verifica = esito; });
        // Issue 352: ricarica i disclaimer al cambio lingua (testi it/en).
        this.translate.onLangChange.subscribe(() => this._loadServizioDisclaimers());
        this.route.queryParams.subscribe((qp) => {
            this._requestedFase = qp['fase'] || null;
            this._apiRichiesta = qp['api'] || null;
        });
        this.route.params.subscribe((params) => {
            this.id = params['id'];
            this._loadStepWizard();
            this.configService.getConfig('allegati').subscribe((cfg: any) => {
                this._allegatiConfig = cfg;
                this._showAllAttachments = cfg?.showAllAttachments || false;
            });
            this.configService.getConfig(this.model).subscribe((config: any) => {
                this.config = config;
                this._loadService();
            });
        });
    }

    /** Carica la config delle fasi: remota se presente, altrimenti MOCK FE. */
    private _loadStepWizard() {
        const cfg = Tools.Configurazione?.servizio || {};
        // Issue 352: la config remota usa la chiave `stati`. Normalizzazione
        // difensiva: eventuali config legacy con `stati_adesione` vengono mappate.
        const _pick = (remote: any, fallback: StepWizardItem[]) =>
            (Array.isArray(remote) && remote.length)
                ? remote.map((s: any) => ({ ...s, stati: s.stati ?? s.stati_adesione ?? [] }))
                : fallback;
        this.stepWizard = _pick(cfg.step_wizard, STEP_WIZARD_SERVIZIO_FALLBACK);
        this.stepWizardCollaudo = _pick(cfg.step_wizard_collaudo, STEP_WIZARD_COLLAUDO_SERVIZIO);
        this.stepWizardProduzione = _pick(cfg.step_wizard_produzione, STEP_WIZARD_PRODUZIONE_SERVIZIO);
    }

    // ─── Issue 352: disclaimer del servizio ──────────────────────────────────

    /** Carica i disclaimer del servizio (GET /servizi/{id}/disclaimers).
     *  Errore o lista vuota -> [] (assenza non bloccante, stato normale). */
    private _loadServizioDisclaimers(): void {
        if (!this.id) { return; }
        const languageCode = this.translate.currentLang || this.translate.getDefaultLang() || 'it';
        this.apiService.getDetails('servizi', this.id, 'disclaimers', { params: { language_code: languageCode } }).subscribe({
            next: (response: any) => { this._disclaimers = normalizeServizioDisclaimers(response); },
            error: () => { this._disclaimers = []; }
        });
    }

    /** Disclaimer ambientali di una fase (contesto = collaudo | produzione),
     *  esclusi quelli con `profilo`/`nome_gruppo` (resi altrove). */
    _disclaimersForContesto(code: string | null | undefined): ServizioDisclaimer[] {
        if (code !== 'collaudo' && code !== 'produzione') { return []; }
        return (this._disclaimers || []).filter(d => d.contesto === code && !d.profilo && !d.nome_gruppo);
    }

    /** Disclaimer generali (contesto assente o 'generale'), esclusi profilo/gruppo. */
    get _disclaimersGenerali(): ServizioDisclaimer[] {
        return (this._disclaimers || []).filter(d => (d.contesto || 'generale') === 'generale' && !d.profilo && !d.nome_gruppo);
    }

    /** Variante `.lnk-banner` in base alla severity. */
    _disclaimerVariant(severity?: ServizioDisclaimerSeverity): string {
        switch (severity) {
            case 'ERROR': return 'is-err';
            case 'WARNING': return 'is-warn';
            default: return '';
        }
    }

    /** Icona bootstrap-icons in base alla severity. */
    _disclaimerIcon(severity?: ServizioDisclaimerSeverity): string {
        switch (severity) {
            case 'ERROR': return 'bi-x-circle';
            case 'WARNING': return 'bi-exclamation-triangle';
            default: return 'bi-info-circle';
        }
    }

    private _loadService() {
        if (!this.id) { return; }
        this._spin = true;
        this.apiService.getDetails('servizi', this.id, 'grant').subscribe({
            next: (grant: any) => {
                this._grant = grant;
                this.apiService.getDetails(this.model, this.id).subscribe({
                    next: (response: any) => {
                        this.data = response;
                        this._idDominioEsterno = this.data?.dominio?.soggetto_referente?.organizzazione?.id_organizzazione || null;
                        this._adjustStepWizardTerminal();
                        this._initSelectedFase();
                        this._initBreadcrumb();
                        this._updateOtherActions();
                        this.loadReferenti();
                        this.loadAllegati();
                        this.loadGruppi();
                        this.loadServizioApi();
                        this._loadServizioDisclaimers();
                        this._spin = false;
                    },
                    error: (error: any) => { Tools.OnError(error); this._spin = false; }
                });
            },
            error: (error: any) => { Tools.OnError(error); this._spin = false; }
        });
    }

    /**
     * La fasi-bar promuove la fase a "conclusa" solo se lo stato corrente coincide
     * con l'ultimo stato della fase. La produzione ha due stati terminali
     * (con e senza collaudo): riordino l'array mettendo per ultimo quello applicabile
     * a questo servizio in base a skip_collaudo.
     */
    private _adjustStepWizardTerminal() {
        const terminal = this.data?.skip_collaudo ? 'pubblicato_produzione_senza_collaudo' : 'pubblicato_produzione';
        this.stepWizard = this.stepWizard.map((step) => {
            if (step.code !== 'produzione' || !step.stati?.includes(terminal)) { return step; }
            const stati = step.stati.filter((s: string) => s !== terminal);
            stati.push(terminal);
            return { ...step, stati: stati };
        });
    }

    /** Imposta la fase visualizzata su quella corrente del workflow. */
    private _initSelectedFase() {
        const _saltate = this.getSkippedFasiCodes();
        // `?fase=api` (dopo la creazione): la gestione API e` nel sub-step "In compilazione"
        // del Collaudo, o della Produzione se il collaudo e` saltato.
        if (this._requestedFase === 'api') {
            this._requestedFase = null;
            this._selectedFase = _saltate.includes('collaudo') ? 'produzione' : 'collaudo';
            return;
        }
        // Fase richiesta esplicitamente (es. da un link diretto), se non saltata.
        if (this._requestedFase && !_saltate.includes(this._requestedFase) && this.stepWizard.some((s) => s.code === this._requestedFase)) {
            this._selectedFase = this._requestedFase;
            this._requestedFase = null;
            return;
        }
        const stato = this.data?.stato;
        let fase = this.stepWizard.find((s) => s.stati?.includes(stato) && !_saltate.includes(s.code));
        // Collaudo saltato: la compilazione (bozza) avviene nella fase Produzione.
        if (!fase && _saltate.includes('collaudo') && stato === 'bozza') {
            fase = this.stepWizard.find((s) => s.code === 'produzione');
        }
        this._selectedFase = fase ? fase.code : (this.stepWizard[0]?.code || null);
        // Link a un'API (`?api=`): la lista delle API sta nel Collaudo, o nella Produzione se il collaudo e` saltato
        if (this._apiRichiesta && !['collaudo', 'produzione'].includes(this._selectedFase || '')) {
            this._selectedFase = _saltate.includes('collaudo') ? 'produzione' : 'collaudo';
        }
    }

    /** Fase attualmente visualizzata (selezione utente o fase corrente). */
    get activeFase(): StepWizardItem | null {
        return this.stepWizard.find((s) => s.code === this._selectedFase) || null;
    }

    /** Icona della shell `.env` per la fase (allineamento visuale wizard adesioni). */
    faseIcon(code: string | null | undefined): string {
        switch (code) {
            case 'info_generali': return 'bi-info-circle';
            case 'collaudo': return 'bi-hammer';
            case 'produzione': return 'bi-rocket-takeoff';
            default: return 'bi-diagram-3';
        }
    }

    /**
     * Stato della fase per l'header `.env` (chip): `active`/`completed`/`pending`.
     * Coerente con la derivazione della fasi-bar: confronto della posizione
     * della fase con quella che ospita lo stato corrente del servizio.
     */
    getFaseStatus(code: string | null | undefined): 'active' | 'completed' | 'pending' {
        if (!code) return 'active';
        const steps = this.stepWizard || [];
        const targetIdx = steps.findIndex((s) => s.code === code);
        if (targetIdx === -1) return 'active';

        const cur: string | null = this.data?.stato || null;
        const skipped = this.getSkippedFasiCodes();
        let realIdx = cur ? steps.findIndex((s) => (s.stati || []).includes(cur) && !skipped.includes(s.code)) : -1;
        if (realIdx === -1 && cur === 'bozza' && skipped.includes('collaudo')) {
            realIdx = steps.findIndex((s) => s.code === 'produzione');
        }

        // Stato corrente oltre l'ultima fase mappata: tutte le fasi fino a
        // quella con lo stato piu` avanzato risultano concluse.
        if (realIdx === -1 && cur && this.workflowStati.length > 0) {
            const curWi = this.workflowStati.indexOf(cur);
            let maxIdx = -1;
            steps.forEach((s, i) => {
                (s.stati || []).forEach((st) => {
                    const wi = this.workflowStati.indexOf(st);
                    if (wi !== -1 && curWi > wi) { maxIdx = Math.max(maxIdx, i); }
                });
            });
            realIdx = maxIdx;
        }

        // Nessun match: `info_generali` (stati vuoti) e` attiva in bozza.
        if (realIdx === -1) { return targetIdx === 0 ? 'active' : 'pending'; }

        if (targetIdx < realIdx) { return 'completed'; }
        if (targetIdx === realIdx) {
            // Stato terminale (pubblicato) della fase raggiunto: tutti i
            // sotto-step sono conclusi -> fase conclusa (verde), non attiva.
            if (this._isFaseTerminalReached(code)) { return 'completed'; }
            return 'active';
        }
        return 'pending';
    }

    /**
     * True se lo stato corrente coincide con l'ultimo sotto-step (pubblicato)
     * della fase: la fase e` interamente completata. Stessa logica del
     * `reachedTerminal` del substepper, ma a livello di fase.
     */
    private _isFaseTerminalReached(code: string): boolean {
        const subs = code === 'collaudo'
            ? this.stepWizardCollaudo
            : code === 'produzione'
                ? this.stepWizardProduzione
                : [];
        if (!subs.length) { return false; }
        const lastSub = subs[subs.length - 1];
        return (lastSub.stati || []).includes(this.data?.stato);
    }

    selectFase(code: string) {
        // Cambiando fase, chiudo i pannelli inline aperti: la sezione API di
        // Collaudo/Produzione è un unico blocco condiviso, quindi lasciare aperto
        // un pannello (config/vista/modifica) mostrerebbe l'ambiente precedente
        // (componente non ricreato) → collaudo e produzione con la stessa form.
        if (this._selectedFase !== code) {
            this.closeRifiuto();
            this._configApiId = null;
            this._configApiStartEdit = false;
            this._editApiId = null;
            this._editApiStartEdit = false;
            this._createApiOpen = false;
        }
        this._selectedFase = code;
        // Con 0 API nella nuova fase, riapre subito la form di creazione.
        this._maybeAutoOpenCreateApi();
    }

    /** Sotto-step della fase attualmente visualizzata (vuoto per
     *  `info_generali`, che non ha timeline). */
    get subStepsForActiveFase(): StepWizardItem[] {
        switch (this._selectedFase) {
            case 'collaudo': return this.stepWizardCollaudo;
            case 'produzione': return this.stepWizardProduzione;
            default: return [];
        }
    }

    // ─── Workflow inline (CTA stato successivo nel sub-step attivo) ──────
    // Stessa logica di `<ui-workflow>` (header), riportata inline nel
    // pannello del sub-step come nel wizard adesioni: pulsanti di cambio
    // stato se l'utente ha i permessi, altrimenti disclaimer di attesa.

    /** Config workflow del servizio (package o servizio). */
    private _serviceWorkflow(): any {
        return this.data?.package ? this.generalConfig?.package?.workflow : this.generalConfig?.servizio?.workflow;
    }

    private _serviceRequiredProfiles(): string[] {
        return this.authenticationService.getRequiredProfiles(this.data);
    }

    /** Entry `cambi_stato` del workflow per lo stato corrente del servizio. */
    serviceCambioStato(): any {
        const wf = this._serviceWorkflow();
        if (!wf?.cambi_stato || !this.data) { return null; }
        return wf.cambi_stato.find((i: any) => i.stato_attuale === this.data.stato) || null;
    }

    /** Gate di una transizione (module `servizio`) per ruoli/profili utente. */
    canServiceChangeStatus(type: string, statusName: string = ''): boolean {
        if (!this.data) { return false; }
        return this.authenticationService.canChangeStatus('servizio', this.data.stato, type, this._grant?.ruoli, statusName, this._serviceRequiredProfiles());
    }

    /** True se l'utente ha almeno un'azione di cambio stato disponibile. */
    /** Transizione coerente con `skip_collaudo` (vedi `ui-workflow`). */
    isServiceTransitionVisible(nome: string | null | undefined): boolean {
        return !!nome && this.authenticationService.isTransitionVisibleForSkipCollaudo(this.serviceCambioStato(), nome, !!this.data?.skip_collaudo);
    }

    hasServiceWorkflowActions(): boolean {
        if (!this.data) { return false; }
        return this.canServiceChangeStatus('stato_successivo') || this.canServiceChangeStatus('stati_ulteriori');
    }

    /** Transizione principale del servizio, coerente con `skip_collaudo`. */
    private _transizionePrincipale() {
        return transizioneDaVerificare(this.serviceCambioStato(), !!this.data?.skip_collaudo);
    }

    /** Ruoli che devono agire quando l'utente non ha azioni disponibili (es. il gestore). */
    get ruoliInAttesa(): string[] {
        return this._transizionePrincipale()?.ruoli || [];
    }

    get ruoliInAttesaLabel(): string {
        return this.ruoliInAttesa.map((r: string) => this.translate.instant('APP.SERVICES.WIZARD.RUOLI.' + r)).join(', ');
    }

    /**
     * Dati da completare per la transizione principale che l'utente puo` fare (stesso contratto del
     * check-dati delle adesioni). Senza permesso sulla transizione non si verifica nulla.
     */
    private _verificaCambioStato() {
        const _transizione = this._transizionePrincipale();
        const _puo = !!_transizione && this.canServiceChangeStatus(_transizione.tipo, _transizione.tipo === 'stati_ulteriori' ? _transizione.nome : '');
        if (!this.id || !_transizione || !_puo) { return of(null); }
        const _options = { context: new HttpContext().set(DISABLE_GLOBAL_EXCEPTION_HANDLING, true) };
        return this.apiService.getDetails(this.model, this.id, `check-dati/${_transizione.nome}`, _options).pipe(
            map((response: any): EsitoVerificaServizio | null => response?.esito ? { esito: response.esito, errori: response.errori || [] } : null),
            catchError(() => of(null))
        );
    }

    sezioneDaCompletare(sezione: 'info_generali' | 'referenti'): boolean {
        return sezioneDaCompletare(this._verifica, sezione);
    }

    /** Fase in cui ricade lo stato di arrivo della transizione verificata (es. richiesto_produzione -> produzione). */
    private _faseDellaTransizione(): string | null {
        const _nome = this._transizionePrincipale()?.nome;
        if (!_nome) { return null; }
        if ((this.stepWizardCollaudo || []).some((s: StepWizardItem) => (s.stati || []).includes(_nome))) { return 'collaudo'; }
        if ((this.stepWizardProduzione || []).some((s: StepWizardItem) => (s.stati || []).includes(_nome))) { return 'produzione'; }
        return null;
    }

    /**
     * Verifica riferita alla fase visualizzata: gli errori sui dati del suo ambiente (anche a fase conclusa,
     * li` si correggono) e quelli comuni solo nella fase della transizione; mai quelli dell'altro ambiente.
     */
    private get _verificaFase(): EsitoVerificaServizio | null {
        const _fase = this._selectedFase;
        if (_fase !== 'collaudo' && _fase !== 'produzione') { return null; }
        const _inCorso = _fase === this._faseDellaTransizione();
        if (!_inCorso && this.getFaseStatus(_fase) === 'pending') { return null; }
        return esitoDellAmbiente(this._verifica, _fase, _inCorso);
    }

    apiSezioneDaCompletare(): boolean {
        return apiSezioneDaCompletare(this._verificaFase);
    }

    apiDaCompletare(api: any): boolean {
        return apiDaCompletare(this._verificaFase, api?.id_api);
    }

    /** Sub-step da riaprire come attivi: "In compilazione" quando le API richiedono un'azione. */
    get substepDaRiaprire(): string[] {
        return this.apiSezioneDaCompletare() ? SUBSTEP_COMPILAZIONE : NESSUN_SUBSTEP;
    }

    /** Errori della verifica (della fase visualizzata) nel formato del riepilogo errori. */
    get erroriVerifica(): any[] {
        const _verifica = this._verificaFase;
        return _verifica?.esito === 'ko' ? Tools.filtraErroriComplessi(_verifica.errori) : [];
    }

    /** True se lo stato corrente coincide col sub-step "In compilazione"
     *  della fase attiva (disclaimer di configurazione ancora pertinente). */
    isCompilazioneStep(): boolean {
        const sub = this.subStepsForActiveFase.find((s) => s.code === 'in_compilazione');
        return !!sub && (sub.stati || []).includes(this.data?.stato);
    }

    /** True se lo stato corrente coincide col sub-step "In approvazione" della fase attiva. */
    isApprovazioneStep(): boolean {
        const sub = this.subStepsForActiveFase.find((s) => s.code === 'in_approvazione');
        return !!sub && (sub.stati || []).includes(this.data?.stato);
    }

    /**
     * Rifiuto della richiesta: nel sotto-step "In approvazione", per chi puo` sia autorizzare
     * sia riportare la richiesta allo stato precedente del workflow.
     */
    canRifiutare(): boolean {
        const _entry = this.serviceCambioStato();
        return this.isApprovazioneStep() && !!_entry?.stato_precedente?.nome
            && this.canServiceChangeStatus('stato_successivo') && this.canServiceChangeStatus('stato_precedente');
    }

    get _statoPrecedenteLabel(): string {
        const _nome = this.serviceCambioStato()?.stato_precedente?.nome;
        return _nome ? this.translate.instant('APP.WORKFLOW.STATUS.' + _nome) : '';
    }

    get _oggettoRifiuto(): string {
        const _nome = [this.data?.nome, this.data?.versione ? `v. ${this.data.versione}` : ''].filter(Boolean).join(' ');
        const _stato = this.translate.instant('APP.WORKFLOW.STATUS.' + this.data?.stato);
        return this.translate.instant('APP.WORKFLOW.RIFIUTO.OggettoDefault', { nome: _nome, stato: _stato });
    }

    /** Motivo proposto: il prefisso con l'ambiente dell'autorizzazione rifiutata. */
    get _testoRifiuto(): string {
        return this.translate.instant(chiavePrefissoRifiuto(this.data?.stato));
    }

    openRifiuto() {
        this.__resetError();
        this._rifiutoErrore = '';
        this._rifiutoOpen = true;
    }

    closeRifiuto() {
        this._rifiutoOpen = false;
        this._rifiutoErrore = '';
    }

    /** Cambio di stato verso lo stato precedente e comunicazione ai referenti del servizio, in un'unica operazione. */
    onConfermaRifiuto(rifiuto: WizardRifiuto) {
        const _precedente = this.serviceCambioStato()?.stato_precedente?.nome;
        if (!this.id || !_precedente) { return; }
        const _body = {
            stato: { stato: _precedente },
            messaggio: { oggetto: rifiuto.oggetto, testo: rifiuto.testo, target: ['REFERENTI_SERVIZIO'], includi_tecnici: true }
        };
        this._changingStatus = true;
        this._rifiutoErrore = '';
        this.apiService.postElementRelated(this.model, this.id, 'stato-messaggio', _body).subscribe({
            next: (response: any) => {
                this._rifiutoOpen = false;
                this._applicaCambioStato(response);
                const _status: string = this.translate.instant('APP.WORKFLOW.STATUS.' + this.data.stato);
                Tools.showMessage(this.translate.instant('APP.WORKFLOW.RIFIUTO.Successo', { stato: _status }), 'success', true);
            },
            error: (error: any) => {
                this._changingStatus = false;
                this._rifiutoErrore = Tools.WorkflowErrorMsg(error) || this.utils.GetErrorMsg(error);
            }
        });
    }

    /** Titolo della procedura sopra la timeline della fase attiva. */
    get procedureTitle(): string {
        const key = this._selectedFase === 'produzione'
            ? 'APP.SERVICES.WIZARD.ProcedureProduzione'
            : 'APP.SERVICES.WIZARD.ProcedureCollaudo';
        return this.translate.instant(key);
    }

    /** Link rapidi alle sezioni del servizio (fase Informazioni Generali). */
    get sezioniLinks(): Array<{ route: string; label: string; icon: string }> {
        const _isPackage = this.data?.package || false;
        const _tassonomie = this.authenticationService._getConfigModule('servizio')?.tassonomie_abilitate || false;
        const links = [
            { route: _isPackage ? 'componenti' : 'api', label: _isPackage ? 'APP.SERVICES.TITLE.ComponentsInformations' : 'APP.SERVICES.TITLE.ApiInformations', icon: 'bi bi-code-slash' },
            { route: 'allegati', label: 'APP.SERVICES.TITLE.Attachments', icon: 'bi bi-file-earmark-text' },
            { route: 'referenti', label: 'APP.SERVICES.TITLE.ShowReferents', icon: 'bi bi-people' },
            { route: 'gruppi', label: 'APP.SERVICES.TITLE.ShowGroups', icon: 'bi bi-folder' }
        ];
        if (_tassonomie) {
            links.push({ route: 'categorie', label: 'APP.SERVICES.TITLE.ShowCategories', icon: 'bi bi-tags' });
        }
        return links;
    }

    openSection(route: string) {
        this.router.navigate([this.model, this.id, route]);
    }

    /** Convivenza: torna alla vista classica del servizio (servizio-details),
     *  ora su rotta dedicata `:id/classic` (il default `:id` e' il wizard). */
    openClassic() {
        this.router.navigate([this.model, this.id, 'classic']);
    }

    // -------------------------------------------------------------------------
    // FASE 1 — sezioni collassabili + form Informazioni Generali
    // -------------------------------------------------------------------------

    isPhaseSectionOpen(key: string): boolean {
        return !!this._phaseSectionOpen[key];
    }

    /** Accordion esclusivo: apre la sezione richiesta e chiude le altre. */
    togglePhaseSection(key: string) {
        const willOpen = !this._phaseSectionOpen[key];
        Object.keys(this._phaseSectionOpen).forEach((k) => (this._phaseSectionOpen[k] = false));
        this._phaseSectionOpen[key] = willOpen;
    }

    /** Barra "vai a": toggle esclusivo della sezione; se la apre, ci scorre
     *  sopra. Ricliccando la sezione attiva la richiude (nessuno scroll). */
    goToSection(key: string) {
        const willOpen = !this._phaseSectionOpen[key];
        Object.keys(this._phaseSectionOpen).forEach((k) => (this._phaseSectionOpen[k] = false));
        this._phaseSectionOpen[key] = willOpen;
        if (!willOpen) { return; }
        setTimeout(() => this._scrollaA('phase-section-' + key), 50);
    }

    /**
     * Scrolla SOLO il contenitore .container-scroller fino all'elemento: scrollIntoView
     * propagherebbe lo scroll alla finestra, nascondendo breadcrumb/head-bar.
     */
    private _scrollaA(idElemento: string) {
        const el = document.getElementById(idElemento);
        if (!el) { return; }
        const scroller = el.closest('.container-scroller') as HTMLElement | null;
        if (scroller) {
            const nav = scroller.querySelector('.lnk-section-nav') as HTMLElement | null;
            const offset = (nav?.offsetHeight || 48) + 12;
            const top = scroller.scrollTop + el.getBoundingClientRect().top - scroller.getBoundingClientRect().top - offset;
            scroller.scrollTo({ top: Math.max(0, top), behavior: 'smooth' });
        } else if (typeof el.scrollIntoView === 'function') {
            el.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
        }
    }

    /** Voce "Audit" del menu "tre punti", con la stessa visibilità di "Gestione". */
    get _registroVisibile(): boolean {
        return gestioneServizioVisibile(this.authenticationService, this.data, this._grant?.ruoli);
    }

    /** Permesso di modifica delle informazioni generali. */
    canEditInfo(): boolean {
        return this.authenticationService.canEdit('servizio', 'servizio', this.data?.stato, this._grant?.ruoli);
    }

    get isInfoFormEditing(): boolean {
        return !!this.infoFormRef?.isEdit;
    }

    /** Ingresso/uscita edit del form info, pilotato dal bottone di sezione. */
    enterEditModeForInfoGenerali() {
        this.infoFormRef?.toggleEdit();
    }

    /** Dopo il salvataggio del form info, aggiorna i dati del servizio. */
    onInfoSaved(event: any) {
        this._ripulisciErroreCambioStato();
        if (event?.data) {
            this.data = { ...event.data };
            this._idDominioEsterno = this.data?.dominio?.soggetto_referente?.organizzazione?.id_organizzazione || null;
            this._initSelectedFase();
            this.loadReferenti();
        }
    }

    // -------------------------------------------------------------------------
    // FASE 1 — Referenti (gestione inline)
    // -------------------------------------------------------------------------

    loadReferenti() {
        if (!this.id) { return; }
        this.apiService.getDetails(this.model, this.id, 'referenti').subscribe({
            next: (resp: any) => { this.servizioReferenti = resp?.content || []; this._verificaTrigger$.next(); },
            error: () => { this.servizioReferenti = []; }
        });
        const idDominio = this.data?.dominio?.id_dominio;
        if (idDominio) {
            this.apiService.getDetails('domini', idDominio, 'referenti').subscribe({
                next: (resp: any) => { this.dominioReferenti = resp?.content || []; },
                error: () => { this.dominioReferenti = []; }
            });
        }
    }

    isReferentGroupOpen(key: string): boolean {
        return !!this._referentGroupOpen[key];
    }

    toggleReferentGroup(key: string) {
        this._referentGroupOpen[key] = !this._referentGroupOpen[key];
    }

    /** Permesso di aggiungere/rimuovere referenti (analogo servizio-referenti). */
    canAddReferente(): boolean {
        if (this._solaLettura) { return false; }
        const _ruoli: any = this._grant?.ruoli || [];
        if (this.authenticationService._isDatoSempreModificabile('servizio', 'referenti', _ruoli)) { return true; }
        const _cnm = this.authenticationService._getClassesNotModifiable('servizio', 'servizio', this.data?.stato) || [];
        return _cnm.indexOf('referente') === -1 && _cnm.indexOf('referente_superiore') === -1;
    }

    openAddReferente() {
        if (!this._referentGroupOpen['servizio']) { this._referentGroupOpen['servizio'] = true; }
        this._addReferentOpen = true;
    }

    closeAddReferente() {
        this._addReferentOpen = false;
    }

    onReferentAdded() {
        this._ripulisciErroreCambioStato();
        this._addReferentOpen = false;
        this.loadReferenti();
    }

    confirmDeleteReferente(ref: any) {
        this.utils._confirmDelection(ref, () => this._deleteReferente(ref));
    }

    private _deleteReferente(ref: any) {
        const idUtente = ref?.utente?.id_utente;
        const tipo = ref?.tipo;
        this.apiService.deleteElementRelated(this.model, this.id, `referenti/${idUtente}?tipo_referente=${tipo}`).subscribe({
            next: () => { this._ripulisciErroreCambioStato(); this.loadReferenti(); },
            error: () => {
                Tools.showMessage(this.translate.instant('APP.MESSAGE.ERROR.NoDeleteReferent'), 'danger', true);
            }
        });
    }

    // -------------------------------------------------------------------------
    // FASE 1 — Allegati (gestione inline; upload via AllegatiDialogComponent)
    // -------------------------------------------------------------------------

    loadAllegati() {
        if (!this.id) { return; }
        let query: any = { sort: 'documento.filename,asc' };
        if (!this._showAllAttachments) {
            query = { ...query, tipologia_allegato: TipologiaAllegatoEnum.Generico };
        }
        const aux = { params: this.utils._queryToHttpParams({ ...query }) };
        this.apiService.getDetails(this.model, this.id, 'allegati', aux).subscribe({
            next: (resp: any) => { this.serviceAllegati = resp?.content || []; },
            error: () => { this.serviceAllegati = []; }
        });
    }

    canAddAllegato(): boolean {
        const _tipologie = this.authenticationService.tipologieAllegatoScrivibili(this._grant);
        // Senza selettore di tipologia l'allegato e` sempre generico
        return this._showAllAttachments ? _tipologie.length > 0 : _tipologie.includes('generico');
    }

    canEditAllegato(): boolean {
        return this.authenticationService.canEdit('servizio', 'allegati', this.data?.stato, this._grant?.ruoli);
    }

    /** Aggiunta allegato tramite form INLINE (non più dialog). */
    openAddAllegato() {
        this._addAllegatoOpen = true;
    }

    closeAddAllegato() {
        this._addAllegatoOpen = false;
    }

    onAllegatoAdded() {
        this._ripulisciErroreCambioStato();
        this._addAllegatoOpen = false;
        this.loadAllegati();
    }

    /** Modifica di un allegato ESISTENTE: resta via dialog (richiede uuid). */
    openAllegatoDialog(allegato: any = null) {
        const initialState = {
            model: this.model,
            id: this.id,
            current: allegato || null,
            isEdit: allegato !== null,
            isNew: allegato === null,
            showAllAttachments: this._showAllAttachments,
            multiple: false
        };
        const ref = this.modalService.show(AllegatiDialogComponent, { ignoreBackdropClick: true, initialState });
        ref.content?.onClose?.subscribe((result: boolean) => {
            if (result) { this._ripulisciErroreCambioStato(); this.loadAllegati(); }
        });
    }

    confirmDeleteAllegato(allegato: any) {
        this.utils._confirmDelection(allegato, () => this._deleteAllegato(allegato));
    }

    private _deleteAllegato(allegato: any) {
        this.apiService.deleteElementRelated(this.model, this.id, `allegati/${allegato.uuid}`).subscribe({
            next: () => { this._ripulisciErroreCambioStato(); this.loadAllegati(); },
            error: (error: any) => { Tools.showMessage(this.utils.GetErrorMsg(error), 'danger', true); }
        });
    }

    downloadAllegato(allegato: any, index: number = -1) {
        this._downloadings[index] = true;
        this.apiService.download(this.model, this.id, `allegati/${allegato.uuid}/download`).subscribe({
            next: (response: any) => {
                saveAs(response.body, `${allegato.filename}`);
                this._downloadings[index] = false;
            },
            error: (error: any) => {
                this._downloadings[index] = false;
                Tools.showMessage(this.utils.GetErrorMsg(error), 'danger', true);
            }
        });
    }

    // -------------------------------------------------------------------------
    // FASE 1 — Allegati DI UNA API (pannello inline show/hide per riga API)
    // -------------------------------------------------------------------------

    /** id_api della riga con il pannello allegati aperto (uno per volta). */
    _apiAllegatiOpenId: string | null = null;
    _apiAllegatiList: any[] = [];
    _apiAllegatiAddOpen: boolean = false;
    _apiAllegatiDownloadings: boolean[] = [];
    /** Conteggio allegati per id_api (per il badge accanto alla graffetta). */
    _apiAllegatiCount: { [idApi: string]: number } = {};

    /** Carica il conteggio allegati per ogni API della lista (badge graffetta). */
    private _loadApiAllegatiCounts() {
        (this.servizioApiList || []).forEach((api: any) => {
            let query: any = {};
            if (!this._showAllAttachments) { query = { tipologia_allegato: TipologiaAllegatoEnum.Generico }; }
            const aux = { params: this.utils._queryToHttpParams({ ...query }) };
            this.apiService.getDetails('api', api.id_api, 'allegati', aux).subscribe({
                next: (resp: any) => { this._apiAllegatiCount[api.id_api] = resp?.content?.length || 0; },
                error: () => { this._apiAllegatiCount[api.id_api] = 0; }
            });
        });
    }

    toggleApiAllegati(api: any) {
        if (this._apiAllegatiOpenId === api.id_api) {
            this._apiAllegatiOpenId = null;
            this._apiAllegatiAddOpen = false;
            return;
        }
        // Mutua esclusività: aprendo gli allegati chiudo edit/vista/config e
        // l'eventuale creazione dell'API in corso.
        this._editApiId = null;
        this._editApiStartEdit = false;
        this._configApiId = null;
        this._configApiStartEdit = false;
        this._createApiOpen = false;
        this._apiAllegatiOpenId = api.id_api;
        this._apiAllegatiAddOpen = false;
        this.loadApiAllegati(api.id_api);
    }

    loadApiAllegati(idApi: string) {
        this._apiAllegatiList = [];
        let query: any = { sort: 'documento.filename,asc' };
        if (!this._showAllAttachments) {
            query = { ...query, tipologia_allegato: TipologiaAllegatoEnum.Generico };
        }
        const aux = { params: this.utils._queryToHttpParams({ ...query }) };
        this.apiService.getDetails('api', idApi, 'allegati', aux).subscribe({
            next: (resp: any) => {
                this._apiAllegatiList = resp?.content || [];
                this._apiAllegatiCount[idApi] = this._apiAllegatiList.length;
            },
            error: () => { this._apiAllegatiList = []; }
        });
    }

    openAddApiAllegato() { this._apiAllegatiAddOpen = true; }
    closeAddApiAllegato() { this._apiAllegatiAddOpen = false; }
    onApiAllegatoAdded(api: any) { this._ripulisciErroreCambioStato(); this._apiAllegatiAddOpen = false; this.loadApiAllegati(api.id_api); }

    confirmDeleteApiAllegato(api: any, allegato: any) {
        this.utils._confirmDelection(allegato, () => this._deleteApiAllegato(api, allegato));
    }

    private _deleteApiAllegato(api: any, allegato: any) {
        this.apiService.deleteElementRelated('api', api.id_api, `allegati/${allegato.uuid}`).subscribe({
            next: () => { this._ripulisciErroreCambioStato(); this.loadApiAllegati(api.id_api); },
            error: (error: any) => { Tools.showMessage(this.utils.GetErrorMsg(error), 'danger', true); }
        });
    }

    downloadApiAllegato(api: any, allegato: any, index: number = -1) {
        this._apiAllegatiDownloadings[index] = true;
        this.apiService.download('api', api.id_api, `allegati/${allegato.uuid}/download`).subscribe({
            next: (response: any) => {
                saveAs(response.body, `${allegato.filename}`);
                this._apiAllegatiDownloadings[index] = false;
            },
            error: (error: any) => {
                this._apiAllegatiDownloadings[index] = false;
                Tools.showMessage(this.utils.GetErrorMsg(error), 'danger', true);
            }
        });
    }

    // -------------------------------------------------------------------------
    // FASE 1 — Gruppi (gestione inline; scelta via ModalGroupChoiceComponent)
    // -------------------------------------------------------------------------

    loadGruppi() {
        if (!this.id) { return; }
        this.apiService.getDetails(this.model, this.id, 'gruppi').subscribe({
            next: (resp: any) => { this.servizioGruppi = resp?.content || []; },
            error: () => { this.servizioGruppi = []; }
        });
    }

    /** Permesso di gestione gruppi (analogo servizio-gruppi). */
    canManageGruppi(): boolean {
        if (this._solaLettura) { return false; }
        const _cnm = this.authenticationService._getClassesNotModifiable('servizio', 'servizio', this.data?.stato) || [];
        return _cnm.indexOf('referente') === -1 && _cnm.indexOf('referente_superiore') === -1;
    }

    gruppoLogo(g: any): string {
        return g?.immagine ? `${this.apiUrl}/gruppi/${g.id_gruppo}/immagine` : '';
    }

    openAddGruppo() {
        const initialState = { gruppi: [], selected: [], notSelectable: this.servizioGruppi };
        const ref = this.modalService.show(ModalGroupChoiceComponent, { ignoreBackdropClick: true, initialState });
        ref.content?.onClose?.subscribe((result: any) => {
            const idGruppo = result?.[0]?.id_gruppo;
            if (!idGruppo) { return; }
            this.apiService.postElementRelated(this.model, this.id, `gruppi/${idGruppo}`, {}).subscribe({
                next: () => { this._ripulisciErroreCambioStato(); this.loadGruppi(); },
                error: (error: any) => { Tools.showMessage(this.utils.GetErrorMsg(error), 'danger', true); }
            });
        });
    }

    confirmDeleteGruppo(g: any) {
        this.utils._confirmDelection(g, () => this._deleteGruppo(g));
    }

    private _deleteGruppo(g: any) {
        this.apiService.deleteElementRelated(this.model, this.id, `gruppi/${g.id_gruppo}`).subscribe({
            next: () => { this._ripulisciErroreCambioStato(); this.loadGruppi(); },
            error: (error: any) => { Tools.showMessage(this.utils.GetErrorMsg(error), 'danger', true); }
        });
    }

    // -------------------------------------------------------------------------
    // Elimina servizio (parità con la vista classica): visibile solo se
    // `data.eliminabile`. Conferma -> DELETE /servizi/:id -> torna alla lista.
    // -------------------------------------------------------------------------

    /** Catalogo in sola lettura per l'utente corrente. */
    get _solaLettura(): boolean {
        return this.authenticationService.isSolaLettura();
    }

    /** Motivo mostrato sul pulsante di eliminazione disabilitato. */
    _motivoNonEliminabile(): string {
        const _isPackage = !!this.data?.package;
        const _haApi = !_isPackage && this._apiListLoaded ? (this.servizioApiList?.length || 0) > 0 : null;
        return motivoNonEliminabile(_isPackage, _haApi);
    }

    /** Voce "Elimina": inattiva con il motivo se il servizio non è eliminabile. */
    _aggiornaEliminazione() {
        if (!this.data || this._solaLettura) {
            this._bottomActions = [];
            return;
        }
        const _eliminabile = !!this.data.eliminabile;
        this._bottomActions = [
            new MenuAction({ type: 'divider', enabled: true }),
            new MenuAction({
                type: 'menu',
                title: 'APP.TOOLTIP.DeleteService',
                icon: 'trash',
                action: 'delete_servizio',
                enabled: true,
                danger: true,
                ariaDisabled: !_eliminabile,
                tooltip: _eliminabile ? '' : this._motivoNonEliminabile()
            })
        ];
    }

    confirmDeleteServizio() {
        this.utils._confirmDelection(this.data, () => this._deleteServizio());
    }

    private _deleteServizio() {
        this.apiService.deleteElement(this.model, this.data.id_servizio).subscribe({
            next: () => { this.router.navigate([this.model]); },
            error: (error: any) => {
                this._error = true;
                this._errorMsg = this.utils.GetErrorMsg(error);
            }
        });
    }

    // -------------------------------------------------------------------------
    // Collaudo/Produzione — API del servizio (erogazione per ambiente)
    // -------------------------------------------------------------------------

    /** Carica le API del servizio (ruoli erogato_soggetto_dominio/aderente). */
    loadServizioApi() {
        if (!this.id) { return; }
        const ruoli = ['erogato_soggetto_dominio', 'erogato_soggetto_aderente'];
        const reqs = ruoli.map((ruolo) => {
            const params = this.utils._queryToHttpParams({ id_servizio: this.id, ruolo });
            return this.apiService.getList('api', { params }).pipe(catchError(() => of({ content: [] })));
        });
        forkJoin(reqs).subscribe({
            next: (results: any[]) => {
                const merged = results.reduce((acc: any[], r: any) => acc.concat(r?.content || []), []);
                const seen = new Set<any>();
                this.servizioApiList = merged.filter((a: any) => {
                    if (seen.has(a.id_api)) { return false; }
                    seen.add(a.id_api);
                    return true;
                });
                this._apiListLoaded = true;
                this._aggiornaEliminazione();
                this._maybeAutoOpenCreateApi();
                this._apriApiRichiesta();
                this._loadApiAllegatiCounts();
                this._loadApiRateLimiting();
                this._verificaTrigger$.next();
            },
            error: () => { this.servizioApiList = []; this._apiListLoaded = true; this._aggiornaEliminazione(); this._maybeAutoOpenCreateApi(); }
        });
    }

    /** Quote di rate limiting per API e ambiente: presenti solo nel dettaglio dell'API. */
    _apiRateLimiting: { [idApi: string]: { collaudo: RateLimiting[]; produzione: RateLimiting[] } } = {};
    /** Dati di esempio del rate limiting (`AppConfig.Services.rateLimitingMock`). */
    _rateLimitingMock: boolean = false;

    private _loadApiRateLimiting() {
        const _ordina = (quote: RateLimiting[] | undefined) => [...(quote || [])]
            .sort((a, b) => RATE_LIMITING_PERIODI.indexOf(a.periodo) - RATE_LIMITING_PERIODI.indexOf(b.periodo));
        (this.servizioApiList || []).filter((api: any) => rateLimitingApplicabile(api)).forEach((api: any, indice: number) => {
            // Con i dati di esempio le prime API mostrano le stesse quote del riepilogo
            const _quote = (quote: RateLimiting[] | undefined) => _ordina((this._rateLimitingMock && indice < RATE_LIMITING_MOCK_API) ? quoteMock(quote, indice) : quote);
            this.apiService.getDetails('api', api.id_api).subscribe({
                next: (resp: any) => {
                    this._apiRateLimiting[api.id_api] = {
                        collaudo: _quote(resp?.configurazione_collaudo?.rate_limiting),
                        produzione: _quote(resp?.configurazione_produzione?.rate_limiting)
                    };
                },
                error: () => { delete this._apiRateLimiting[api.id_api]; }
            });
        });
    }

    apiRateLimiting(api: any): RateLimiting[] {
        const _amb = this.currentAmbiente as 'collaudo' | 'produzione' | null;
        return (_amb && this._apiRateLimiting[api?.id_api]?.[_amb]) || [];
    }

    _rateLimitingLabel(periodo: RateLimitingPeriodo): string {
        return RATE_LIMITING_PERIODO_LABEL[periodo] || periodo;
    }

    /** Nome proposto solo per la prima API del servizio. */
    get _nomeApiSuggerito(): string | null {
        return (this.servizioApiList?.length || 0) === 0 ? (nomeApiDaServizio(this.data?.nome) || null) : null;
    }

    /** Nessuna API definita: nella fase in cui la creazione e` consentita
     *  (Collaudo, o Produzione con skip_collaudo) apre gia` la form di creazione
     *  della prima API, come nel flusso precedente. */
    private _maybeAutoOpenCreateApi() {
        if (this._apiListLoaded &&
            (this.servizioApiList?.length || 0) === 0 &&
            this.canCreateApiInPhase() &&
            this.canAddApi() &&
            !this._createApiOpen) {
            this._createApiOpen = true;
        }
    }

    /** Ambiente della fase visualizzata (collaudo/produzione), o null. */
    get currentAmbiente(): string | null {
        return (this._selectedFase === 'collaudo' || this._selectedFase === 'produzione') ? this._selectedFase : null;
    }

    /** True se l'API ha una configurazione per l'ambiente della fase attiva. */
    apiHasConfig(api: any): boolean {
        if (this.currentAmbiente === 'collaudo') { return !!api?.configurazione_collaudo; }
        if (this.currentAmbiente === 'produzione') { return !!api?.configurazione_produzione; }
        return false;
    }

    apiProfilo(api: any): string {
        const g = api?.gruppi_auth_type;
        if (Array.isArray(g) && g.length) {
            return g.length === 1 ? g[0].profilo : this.translate.instant('APP.LABEL.Multipli');
        }
        return '';
    }

    openApiConfig(api: any) {
        const amb = this.currentAmbiente || 'collaudo';
        this.router.navigate([this.model, this.id, 'api', api.id_api, 'configuration', amb]);
    }

    /** Modifica delle informazioni generali dell'API (matita): apre il pannello
     *  a tab sul solo tab "Informazioni generali". */
    openApiInfo(api: any) {
        this._createApiOpen = false;
        this._closeApiAllegati();
        this._configApiTab = 'info_generali';
        this._configApiStartEdit = true;
        this._configApiId = api.id_api;
    }

    /** Configurazione per ambiente dell'API inline (Configura): apre il pannello
     *  a tab sul solo tab dell'ambiente corrente (collaudo/produzione). */
    openApiSettings(api: any) {
        // Una sola form aperta per volta: chiude creazione e allegati.
        this._createApiOpen = false;
        this._closeApiAllegati();
        this._configApiTab = this.currentAmbiente;
        this._configApiStartEdit = true;
        this._configApiId = api.id_api;
    }

    /** Configurazione per ambiente dell'API inline in sola lettura. */
    openApiSettingsView(api: any) {
        this._createApiOpen = false;
        this._closeApiAllegati();
        this._configApiTab = this.currentAmbiente;
        this._configApiStartEdit = false;
        this._configApiId = api.id_api;
    }

    closeApiSettings() {
        this._configApiId = null;
        this._configApiStartEdit = false;
        this._configApiTab = null;
    }

    onApiSettingsSaved(_event: any) {
        this._ripulisciErroreCambioStato();
        this._configApiId = null;
        this._configApiStartEdit = false;
        this._configApiTab = null;
        this.loadServizioApi();
    }


    // -------------------------------------------------------------------------
    // FASE 1 — API: creazione inline (embed ServizioApiDetailsComponent)
    // -------------------------------------------------------------------------

    canAddApi(): boolean {
        return this.authenticationService.canManageApi(this._grant);
    }

    /** La creazione dell'API e` disponibile nel Collaudo; in Produzione solo
     *  quando il collaudo e` saltato (skip_collaudo), che rende la produzione
     *  l'ambiente di compilazione iniziale. */
    canCreateApiInPhase(): boolean {
        if (this._selectedFase === 'collaudo') { return true; }
        if (this._selectedFase === 'produzione') { return !!this.data?.skip_collaudo; }
        return false;
    }

    canEditApi(): boolean {
        return this.authenticationService.canEdit('servizio', 'api', this.data?.stato, this._grant?.ruoli);
    }

    canDeleteApi(): boolean {
        return this.authenticationService.canManageApi(this._grant);
    }

    confirmDeleteApi(api: any) {
        this.utils._confirmDelection(api, () => this._deleteApi(api));
    }

    private _deleteApi(api: any) {
        this.apiService.deleteElement('api', api.id_api).subscribe({
            next: () => {
                if (this._editApiId === api.id_api) { this.closeEditApi(); }
                if (this._apiAllegatiOpenId === api.id_api) { this._closeApiAllegati(); }
                this._ripulisciErroreCambioStato();
                this.loadServizioApi();
            },
            error: (error: any) => {
                Tools.showMessage(this.utils.GetErrorMsg(error), 'danger', true);
            }
        });
    }

    openCreateApi() {
        // Una sola form aperta per volta: chiude config/vista e allegati.
        this._configApiId = null;
        this._configApiStartEdit = false;
        this._closeApiAllegati();
        this._editApiId = null;
        this._createApiOpen = true;
    }

    closeCreateApi() {
        this._createApiOpen = false;
    }

    /** Apre in sola lettura le informazioni generali dell'API indicata dal link (`?api=`). */
    private _apriApiRichiesta() {
        const _id = this._apiRichiesta;
        if (!_id || !this.servizioApiList.some((a: any) => a.id_api === _id)) { return; }
        this._apiRichiesta = null;
        this._substepApertiDaLink = SUBSTEP_COMPILAZIONE;
        this._createApiOpen = false;
        this._closeApiAllegati();
        this._configApiTab = 'info_generali';
        this._configApiStartEdit = false;
        this._configApiId = _id;
        setTimeout(() => this._scrollaA('api-' + _id), 300);
    }

    /** Vista sola lettura delle informazioni generali di un'API (embedded). */
    openApiView(api: any) {
        this._phaseSectionOpen['api'] = true;
        this._createApiOpen = false;
        this._closeApiAllegati();
        this._editApiStartEdit = false;
        this._editApiId = api.id_api;
    }

    /** Modifica delle informazioni generali di un'API (embedded, in edit). */
    openEditApi(api: any) {
        this._phaseSectionOpen['api'] = true;
        this._createApiOpen = false;
        this._closeApiAllegati();
        this._editApiStartEdit = true;
        this._editApiId = api.id_api;
    }

    /** Chiude il pannello allegati di una API (aprendo edit/vista). */
    private _closeApiAllegati() {
        this._apiAllegatiOpenId = null;
        this._apiAllegatiAddOpen = false;
    }

    closeEditApi() {
        this._editApiId = null;
        this._editApiStartEdit = false;
    }

    onApiSaved(_event: any) {
        this._ripulisciErroreCambioStato();
        this._createApiOpen = false;
        this._editApiId = null;
        this._editApiStartEdit = false;
        this.loadServizioApi();
    }

    /** Etichetta tradotta della visibilita` del servizio per il riepilogo info. */
    _visibilitaLabel(): string {
        return etichettaVisibilitaServizio(this.translate, this.data?.visibilita, this.data?.dominio?.visibilita);
    }

    /** Fase "collaudo" saltata quando il servizio ha `skip_collaudo`. */
    getSkippedFasiCodes(): string[] {
        return this.data?.skip_collaudo ? ['collaudo'] : [];
    }

    /** Produzione bloccata finché il servizio non è pubblicato in collaudo,
     *  tranne nel percorso `skip_collaudo` (produzione raggiungibile da bozza). */
    getDisabledFasiCodes(): string[] {
        // La gestione API e` stata spostata nel Collaudo: la fase dev'essere
        // raggiungibile anche con 0 API (l'API si crea li`), quindi non si blocca
        // piu` in base al numero di API.
        if (this.data?.skip_collaudo) { return []; }
        const curIdx = this.workflowStati.indexOf(this.data?.stato);
        const pubCollaudoIdx = this.workflowStati.indexOf('pubblicato_collaudo');
        if (curIdx !== -1 && pubCollaudoIdx !== -1 && curIdx < pubCollaudoIdx) {
            return ['produzione'];
        }
        return [];
    }

    onWorkflowAction(event: any) {
        this.__resetError();
        this.utils.__confirmCambioStatoServizio(event, this.data, this._changeStatus.bind(this), true);
    }

    _changeStatus(event: any, _service: any) {
        this._changingStatus = true;
        const _url: string = `${this.model}/${this.id}/stato`;
        const _body: any = { stato: event.status.nome };
        this.apiService.saveElement(_url, _body).subscribe({
            next: (response: any) => {
                this._applicaCambioStato(response);
                const _status: string = this.translate.instant('APP.WORKFLOW.STATUS.' + this.data.stato);
                const _msg: string = this.translate.instant('APP.WORKFLOW.MESSAGE.ChangeStatusSuccess', { status: _status });
                Tools.showMessage(_msg, 'success', true);
            },
            error: (error: any) => {
                this._changingStatus = false;
                this._error = true;
                this._errorMsg = Tools.WorkflowErrorMsg(error);
                this._errors = Tools.filtraErroriComplessi(error.error?.errori);
                this._erroreCambioStato = true;
                Tools.showMessage(this.translate.instant('APP.WORKFLOW.MESSAGE.ChangeStatusError', { status: this.translate.instant('APP.WORKFLOW.STATUS.' + event.status.nome) }), 'danger', true);
                this._updateData = new Date().getTime().toString();
                this._showStatusError();
            }
        });
    }

    /** Aggiorna il wizard con il servizio restituito da un cambio di stato. */
    private _applicaCambioStato(response: any) {
        this.data = { ...response };
        this._changingStatus = false;
        this._initSelectedFase();
        this._verificaTrigger$.next();
        // I disclaimer dipendono dallo stato del servizio: dopo un cambio
        // di stato vanno ricaricati, altrimenti restano quelli dello stato
        // precedente (es. resta "Bozza" fino al reload della pagina).
        this._loadServizioDisclaimers();
        this._updateData = new Date().getTime().toString();
    }

    private _initBreadcrumb() {
        const _nome: string = this.data?.nome || `${this.id}`;
        const _versione: string = this.data?.versione;
        const title = (_nome && _versione) ? `${_nome} v. ${_versione}` : _nome;
        this.breadcrumbs = [
            { label: 'APP.TITLE.Services', url: '/servizi', type: 'link', iconBs: 'grid-3x3-gap' },
            { label: title, url: '', type: 'link' }
        ];
    }

    onBreadcrumb(event: any) {
        if (event?.url) { this.router.navigate([event.url]); }
    }

    // -------------------------------------------------------------------------
    // Top-area — azioni (app-monitor-dropdown), come in servizio-details
    // -------------------------------------------------------------------------

    _canJoin(): boolean {
        const _usePackage = this.data?.package || false;
        return this.authenticationService.canJoin('servizio', this.data?.stato, _usePackage);
    }

    _canMonitoraggioMapper = (): boolean => {
        return this.authenticationService.canMonitoraggio(this._grant?.ruoli);
    }

    /** Abilita/disabilita le azioni in base ai permessi (come servizio-details). */
    _updateOtherActions() {
        this._aggiornaEliminazione();
        const _isGestore = this.authenticationService.isGestore();
        const _canJoin = this._canJoin();
        this._otherActions = this._otherActions.map((item: any) => {
            let _enabled = true;
            switch (item.action) {
                case 'join_service':
                    _enabled = _canJoin && !this._solaLettura;
                    break;
                case 'download_service':
                    _enabled = _canJoin;
                    break;
                default:
                    if (item.type === 'divider') { _enabled = _canJoin; }
            }
            let _subMenus: any[] = [];
            if (item.submenus) {
                _subMenus = item.submenus.map((subItem: any) => {
                    let _subEnabled = true;
                    if (subItem.action === 'download_service_extended') { _subEnabled = _isGestore; }
                    return { ...subItem, enabled: _subEnabled };
                });
            }
            const _item = { ...item, enabled: _enabled };
            if (_subMenus.length > 0) { _item.submenus = _subMenus; }
            return _item;
        });
    }

    onActionMonitor(event: any) {
        let url = '';
        switch (event.action) {
            case 'join_service':
                this._joinServizio();
                break;
            case 'download_service':
                this._downloadServizioExport();
                break;
            case 'download_service_extended':
                this._downloadServizioEstesoExport();
                break;
            case 'backview':
                this.router.navigate([`/servizi/${this.data.id_servizio}/view`]);
                break;
            case 'delete_servizio':
                this.confirmDeleteServizio();
                break;
            default:
                url = `/servizi/${this.data.id_servizio}/${event.action}`;
                this.router.navigate([url], { queryParamsHandling: 'preserve' });
                break;
        }
    }

    _joinServizio() {
        this.router.navigate(['adesioni', 'new', 'edit'], { queryParams: { id_servizio: this.id } });
    }

    _downloadServizioExport() {
        this._downloading = true;
        this.apiService.download(this.model, this.id, `export`).subscribe({
            next: (response: any) => {
                saveAs(response.body, Tools.GetFilenameFromHeader(response));
                this._downloading = false;
            },
            error: (error: any) => {
                this._downloading = false;
                Tools.showMessage(this.utils.GetErrorMsg(error), 'danger', true);
            }
        });
    }

    _downloadServizioEstesoExport() {
        this._downloading = true;
        const aux = this.utils._queryToHttpParams({ id_servizio: [this.id] });
        this.apiService.download(`${this.model}-export`, null, undefined, aux).subscribe({
            next: (response: any) => {
                saveAs(response.body, Tools.GetFilenameFromHeader(response));
                this._downloading = false;
            },
            error: (error: any) => {
                this._downloading = false;
                Tools.showMessage(this.utils.GetErrorMsg(error), 'danger', true);
            }
        });
    }

    _backToDetails() {
        this.router.navigate([this.model, this.id]);
    }

    __resetError() {
        this._error = false;
        this._errorFromStatus = false;
        this._erroreCambioStato = false;
        this._errorMsg = '';
        this._errors = [];
    }

    private _ripulisciErroreCambioStato() {
        if (this._erroreCambioStato) { this.__resetError(); }
    }

    /** Porta l'utente sull'errore sotto i pulsanti di cambio stato: resta sulla fase visualizzata se li mostra,
     *  altrimenti (azione dalla testata) va sulla fase della transizione; senza pulsanti l'errore resta in testa al wizard.
     *  La fase dello stato corrente non basta: `pubblicato_collaudo` chiude il Collaudo ma i pulsanti sono in Produzione. */
    private _showStatusError() {
        this._errorFromStatus = true;
        this._cdr.detectChanges();
        let el = document.getElementById('service-status-error');
        if (!el) {
            const _fase = this._faseDellaTransizione();
            if (_fase) {
                this.selectFase(_fase);
            } else {
                this._initSelectedFase();
            }
            this._cdr.detectChanges();
            el = document.getElementById('service-status-error');
        }
        if (!el) {
            this._errorFromStatus = false;
            return;
        }
        const _el = el;
        setTimeout(() => _el.scrollIntoView({ behavior: 'smooth', block: 'center' }));
    }
}
