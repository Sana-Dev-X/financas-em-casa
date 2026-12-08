import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { ApiService } from './api.service';
import { DeletedHistory } from './deleted-history';

const entry = {
  entityId: 'deleted-1', deletedAt: '2026-12-08T12:00:00Z', deletedBy: 'Maria', summary: 'Conta excluída.',
};

describe('DeletedHistory', () => {
  it('loads deleted entries and opens their preserved audit trail', async () => {
    const api = {
      deletedAudit: vi.fn(() => of([entry])),
      auditTrail: vi.fn(() => of([])),
    };
    await TestBed.configureTestingModule({
      imports: [DeletedHistory],
      providers: [{ provide: ApiService, useValue: api }],
    }).compileComponents();
    const fixture = TestBed.createComponent(DeletedHistory);
    fixture.componentRef.setInput('entityType', 'BILL');
    fixture.detectChanges();
    const component = fixture.componentInstance;

    expect(api.deletedAudit).toHaveBeenCalledWith('BILL');
    expect(component.entries()).toEqual([entry]);
    component.open(entry);
    expect(api.auditTrail).toHaveBeenCalledWith('BILL', 'deleted-1');
    expect(component.selectedId()).toBe('deleted-1');
    component.closeHistory();
    expect(component.selectedId()).toBe('');
  });
});
