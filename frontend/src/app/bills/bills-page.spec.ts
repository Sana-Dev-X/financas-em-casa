import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { ApiService } from '../core/api.service';
import { Bill, Installment } from '../core/models';
import { BillsPage } from './bills-page';

const installment = (id: string, number: number, dueDate: string, amount: number, status: 'PENDING' | 'PAID'): Installment => ({
  id, billId: 'bill-1', billName: 'Internet', ownerId: 'user-1', ownerName: 'Maria', number, dueDate, amount, status,
  paidAt: status === 'PAID' ? '2026-11-05T12:00:00Z' : null,
});

const internet: Bill = {
  id: 'bill-1', ownerId: 'user-1', ownerName: 'Maria', createdById: 'user-1', createdByName: 'Maria',
  approvalStatus: 'APPROVED', respondedAt: null, name: 'Internet', description: 'Plano residencial', portalLink: null,
  category: 'UTILITIES', amount: 99.9, firstDueDate: '2026-11-05', recurrence: 'MONTHLY', totalInstallments: null,
  paidInstallments: 1, pendingInstallments: 1, pendingAmount: 99.9,
  transferRecipientId: null, transferRecipientName: null, transferRequestedById: null, transferRequestedByName: null,
  transferStatus: null, transferRequestedAt: null, transferRespondedAt: null, archivedAt: null,
  installments: [installment('i-2', 2, '2026-12-05', 99.9, 'PENDING'), installment('i-1', 1, '2026-11-05', 90, 'PAID')],
};
const rent: Bill = {
  ...internet, id: 'bill-2', name: 'Aluguel', description: null, category: 'HOUSING', amount: 1500,
  paidInstallments: 0, pendingInstallments: 1, pendingAmount: 1500,
  installments: [{ ...installment('i-3', 1, '2026-12-10', 1500, 'PENDING'), billId: 'bill-2', billName: 'Aluguel' }],
};

describe('BillsPage', () => {
  let component: BillsPage;
  let api: {
    bills: ReturnType<typeof vi.fn>;
    reversePayment: ReturnType<typeof vi.fn>;
    archiveBill: ReturnType<typeof vi.fn>;
    unarchiveBill: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    api = {
      bills: vi.fn(() => of([internet, rent])),
      reversePayment: vi.fn(() => of({ ...internet.installments[1], status: 'PENDING', paidAt: null })),
      archiveBill: vi.fn(() => of({ ...internet, archivedAt: '2026-12-08T12:00:00Z' })),
      unarchiveBill: vi.fn(() => of(internet)),
    };
    await TestBed.configureTestingModule({
      imports: [BillsPage],
      providers: [{ provide: ApiService, useValue: api }],
    }).compileComponents();
    const fixture = TestBed.createComponent(BillsPage);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  afterEach(() => vi.restoreAllMocks());

  it('filters bills by name and category', () => {
    component.search.set('internet');
    expect(component.filteredBills().map(bill => bill.id)).toEqual(['bill-1']);
    component.categoryFilter.set('HOUSING');
    expect(component.filteredBills()).toEqual([]);
    component.clearFilters();
    component.categoryFilter.set('HOUSING');
    expect(component.filteredBills().map(bill => bill.id)).toEqual(['bill-2']);
  });

  it('filters installments by status and due date', () => {
    component.statusFilter.set('PAID');
    expect(component.filteredBills().map(bill => bill.id)).toEqual(['bill-1']);
    expect(component.visibleInstallments(internet).map(item => item.id)).toEqual(['i-1']);
    component.clearFilters();
    component.dueFrom.set('2027-01-01');
    expect(component.filteredBills()).toEqual([]);
  });

  it('sorts installments by the selected column and toggles direction', () => {
    expect(component.visibleInstallments(internet).map(item => item.id)).toEqual(['i-1', 'i-2']);
    component.sortBy('amount');
    expect(component.visibleInstallments(internet).map(item => item.id)).toEqual(['i-1', 'i-2']);
    component.sortBy('amount');
    expect(component.visibleInstallments(internet).map(item => item.id)).toEqual(['i-2', 'i-1']);
    component.sortBy('number');
    expect(component.visibleInstallments(internet).map(item => item.id)).toEqual(['i-1', 'i-2']);
  });

  it('opens editing in a centered modal instead of the creation panel', () => {
    component.openCreate();
    component.edit(internet);
    expect(component.showForm()).toBe(false);
    expect(component.showEditModal()).toBe(true);
    expect(component.editingId()).toBe('bill-1');
    component.closeEdit();
    expect(component.showEditModal()).toBe(false);
    expect(component.editingId()).toBe('');
  });

  it('reloads bills from the API when visibility changes', () => {
    component.changeVisibility('ARCHIVED');
    expect(api.bills).toHaveBeenLastCalledWith('ARCHIVED');
    expect(component.visibility()).toBe('ARCHIVED');
    component.changeVisibility('ALL');
    expect(api.bills).toHaveBeenLastCalledWith('ALL');
  });

  it('reverses a paid installment after confirmation', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    component.reversePayment(internet.installments[1]);
    expect(api.reversePayment).toHaveBeenCalledWith('i-1');
    expect(component.notice()).toContain('Pagamento estornado');
  });

  it('archives and unarchives a bill through the dedicated endpoints', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    component.toggleArchive(internet);
    expect(api.archiveBill).toHaveBeenCalledWith('bill-1');
    component.toggleArchive({ ...internet, archivedAt: '2026-12-08T12:00:00Z' });
    expect(api.unarchiveBill).toHaveBeenCalledWith('bill-1');
  });
});
