import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { ApiService } from '../core/api.service';
import { Income } from '../core/models';
import { IncomesPage } from './incomes-page';

const incomes: Income[] = [
  { id: 'i-1', seriesId: null, description: 'Salário', type: 'SALARY', amount: 3000, receiptDate: '2026-12-05', recurrence: 'MONTHLY', receivedAt: '2026-12-05T10:00:00Z', received: true },
  { id: 'i-2', seriesId: null, description: 'Freelance', type: 'OTHER', amount: 800, receiptDate: '2026-11-20', recurrence: 'NONE', receivedAt: null, received: false },
  { id: 'i-3', seriesId: null, description: 'Reembolso', type: 'OTHER', amount: 150, receiptDate: '2026-12-18', recurrence: 'NONE', receivedAt: null, received: false },
];

describe('IncomesPage', () => {
  let component: IncomesPage;
  let api: {
    incomes: ReturnType<typeof vi.fn>;
    reverseReceipt: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    api = {
      incomes: vi.fn(() => of(incomes)),
      reverseReceipt: vi.fn(() => of({ ...incomes[0], received: false, receivedAt: null })),
    };
    await TestBed.configureTestingModule({
      imports: [IncomesPage],
      providers: [{ provide: ApiService, useValue: api }],
    }).compileComponents();
    const fixture = TestBed.createComponent(IncomesPage);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  afterEach(() => vi.restoreAllMocks());

  it('filters incomes by receipt period and validates the interval', () => {
    component.periodFrom.set('2026-12-01');
    component.periodTo.set('2026-12-31');
    expect(component.filteredIncomes().map(item => item.id)).toEqual(['i-3', 'i-1']);
    component.periodFrom.set('2027-01-01');
    expect(component.periodError()).toBe(true);
    expect(component.filteredIncomes()).toEqual([]);
    component.clearPeriod();
    expect(component.filteredIncomes()).toHaveLength(3);
  });

  it('sorts incomes by the selected column and toggles direction', () => {
    component.sortBy('amount');
    expect(component.filteredIncomes().map(item => item.id)).toEqual(['i-3', 'i-2', 'i-1']);
    component.sortBy('amount');
    expect(component.filteredIncomes().map(item => item.id)).toEqual(['i-1', 'i-2', 'i-3']);
    component.sortBy('description');
    expect(component.filteredIncomes().map(item => item.id)).toEqual(['i-2', 'i-3', 'i-1']);
  });

  it('allows editing a received income without changing recurrence', () => {
    component.edit(incomes[0]);
    expect(component.showForm()).toBe(true);
    expect(component.editingReceived()).toBe(true);
    expect(component.form.controls.recurrence.disabled).toBe(true);
    expect(component.form.getRawValue().amount).toBe(3000);
  });

  it('reverses a received income after confirmation', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    component.reverse(incomes[0]);
    expect(api.reverseReceipt).toHaveBeenCalledWith('i-1');
    expect(component.notice()).toContain('Recebimento estornado');
  });
});
