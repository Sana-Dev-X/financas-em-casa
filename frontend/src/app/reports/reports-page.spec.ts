import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { ApiService } from '../core/api.service';
import { MonthlyReport } from '../core/models';
import { ReportsPage } from './reports-page';

const reports: MonthlyReport[] = [
  { month: '2026-10', expectedBills: 300, paidExpenses: 100, expectedIncomes: 1000, receivedIncomes: 900, projectedBalance: 700, actualBalance: 800 },
  { month: '2026-11', expectedBills: 100, paidExpenses: 400, expectedIncomes: 1200, receivedIncomes: 1100, projectedBalance: 1100, actualBalance: 700 },
  { month: '2026-12', expectedBills: 200, paidExpenses: 200, expectedIncomes: 1100, receivedIncomes: 1000, projectedBalance: 900, actualBalance: 800 },
];

describe('ReportsPage', () => {
  let component: ReportsPage;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ReportsPage],
      providers: [{ provide: ApiService, useValue: { monthlyReport: () => of(reports) } }],
    }).compileComponents();
    const fixture = TestBed.createComponent(ReportsPage);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('sorts the monthly table without changing the chronological chart', () => {
    component.sortBy('expectedBills');
    expect(component.sortedData().map(item => item.month)).toEqual(['2026-11', '2026-12', '2026-10']);
    expect(component.data().map(item => item.month)).toEqual(['2026-10', '2026-11', '2026-12']);
    expect(component.chartPoints().map(item => item.label)).toEqual(reports.map(item => component.formatMonth(item.month)));
    expect(component.chartPoints().map(item => item.value)).toEqual([100, 400, 200]);
    component.sortBy('expectedBills');
    expect(component.sortedData().map(item => item.month)).toEqual(['2026-10', '2026-12', '2026-11']);
  });
});
