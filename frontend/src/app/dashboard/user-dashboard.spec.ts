import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { ApiService } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { Dashboard } from '../core/models';
import { UserDashboard } from './user-dashboard';

const dashboard: Dashboard = {
  pendingTotal: 600, pendingThisMonth: 600, overdueTotal: 0, paidThisMonth: 0, pendingCount: 2, overdueCount: 0,
  upcomingInstallments: [
    { id: 'i-1', billId: 'b-1', billName: 'Internet', ownerId: 'u-1', ownerName: 'Maria', number: 1, dueDate: '2026-12-05', amount: 100, status: 'PENDING', paidAt: null },
    { id: 'i-2', billId: 'b-2', billName: 'Aluguel', ownerId: 'u-1', ownerName: 'Maria', number: 2, dueDate: '2026-12-10', amount: 500, status: 'PENDING', paidAt: null },
  ],
};

describe('UserDashboard', () => {
  let component: UserDashboard;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [UserDashboard],
      providers: [
        provideRouter([]),
        { provide: ApiService, useValue: { dashboard: () => of(dashboard) } },
        { provide: AuthService, useValue: { user: () => ({ name: 'Maria' }) } },
      ],
    }).compileComponents();
    const fixture = TestBed.createComponent(UserDashboard);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('sorts upcoming installments by every selected column', () => {
    component.sortBy('amount');
    expect(component.sortedUpcoming().map(item => item.id)).toEqual(['i-1', 'i-2']);
    component.sortBy('amount');
    expect(component.sortedUpcoming().map(item => item.id)).toEqual(['i-2', 'i-1']);
    component.sortBy('billName');
    expect(component.sortedUpcoming().map(item => item.id)).toEqual(['i-2', 'i-1']);
    expect(dashboard.upcomingInstallments.map(item => item.id)).toEqual(['i-1', 'i-2']);
  });
});
