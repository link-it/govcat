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
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { firstValueFrom, of, throwError } from 'rxjs';
import { ReferenteAddFormComponent } from './referente-add-form.component';
import { RUOLI_ORG_REFERENTE } from '@app/services/utils.service';

describe('ReferenteAddFormComponent', () => {
  let component: ReferenteAddFormComponent;
  let mockUtils: any;

  beforeEach(() => {
    mockUtils = { getUtenti: vi.fn().mockReturnValue(of([{ id_utente: 'u1', nome: 'Mario', cognome: 'Rossi' }])) };
    component = new ReferenteAddFormComponent({} as any, mockUtils);
    component.idOrganizzazione = 'org1';
    component.ngOnInit();
  });

  it('should preselect the "referente" type with the users already loaded', async () => {
    expect(component._formGroup.get('tipo')?.value).toBe('referente');
    expect(component._formGroup.get('id_utente')?.enabled).toBe(true);
    expect(mockUtils.getUtenti).toHaveBeenCalledWith('', null, 'abilitato', 'org1', RUOLI_ORG_REFERENTE);
    expect(await firstValueFrom(component.referenti$)).toEqual([{ id_utente: 'u1', nome: 'Mario', cognome: 'Rossi' }]);
  });

  it('should add the referent to the entity of the model (service, subscription or domain)', () => {
    const api = { postElementRelated: vi.fn().mockReturnValue(of({ id: 'r1' })) };
    const c = new ReferenteAddFormComponent(api as any, mockUtils);
    c.id = 'a1';
    c.model = 'adesioni';
    c.ngOnInit();
    let salvato: any = null;
    c.saved.subscribe((r: any) => { salvato = r; });
    c._formGroup.patchValue({ tipo: 'referente_tecnico', id_utente: 'u1' });
    c.onSubmit();
    expect(api.postElementRelated).toHaveBeenCalledWith('adesioni', 'a1', 'referenti', { tipo: 'referente_tecnico', id_utente: 'u1' });
    expect(salvato).toEqual({ id: 'r1' });
    expect(c.saving).toBe(false);
  });

  it('should show the backend error and not submit an incomplete form', () => {
    mockUtils.GetErrorMsg = vi.fn().mockReturnValue('Errore');
    const api = { postElementRelated: vi.fn().mockReturnValue(throwError(() => ({ status: 409 }))) };
    const c = new ReferenteAddFormComponent(api as any, mockUtils);
    c.id = 'd1';
    c.model = 'domini';
    c.ngOnInit();
    c._formGroup.patchValue({ id_utente: null });
    c.onSubmit();
    expect(api.postElementRelated).not.toHaveBeenCalled();
    c._formGroup.patchValue({ id_utente: 'u1' });
    c.onSubmit();
    expect(c._error).toBe(true);
    expect(c._errorMsg).toBe('Errore');
  });

  it('should emit the closing', () => {
    let chiuso = false;
    component.close.subscribe(() => { chiuso = true; });
    component.onCancel();
    expect(chiuso).toBe(true);
  });

  it('should reload the users when the type changes', () => {
    mockUtils.getUtenti.mockClear();
    component._formGroup.get('tipo')?.setValue('referente_tecnico');
    component.onChangeTipo(null);
    expect(component._formGroup.get('id_utente')?.value).toBeNull();
    expect(mockUtils.getUtenti).toHaveBeenCalledTimes(1);
  });
});
