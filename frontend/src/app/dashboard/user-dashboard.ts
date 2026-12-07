import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { Dashboard, Installment } from '../core/models';

type SortColumn = 'billName' | 'number' | 'dueDate' | 'amount' | 'status';

@Component({
  selector: 'app-user-dashboard',
  imports: [CurrencyPipe, DatePipe, RouterLink],
  templateUrl: './user-dashboard.html',
})
export class UserDashboard implements OnInit {
  private readonly api = inject(ApiService);
  readonly auth = inject(AuthService);
  readonly data = signal<Dashboard | null>(null);
  readonly loading = signal(true);
  readonly payingId = signal('');
  readonly error = signal('');
  readonly sortColumn = signal<SortColumn>('dueDate');
  readonly sortDirection = signal<'asc' | 'desc'>('asc');
  readonly sortedUpcoming = computed(() => {
    const items = this.data()?.upcomingInstallments ?? [];
    const column = this.sortColumn();
    const direction = this.sortDirection() === 'asc' ? 1 : -1;
    return [...items].sort((a, b) => {
      const first = column === 'status' ? this.isOverdue(a) ? 0 : 1 : a[column];
      const second = column === 'status' ? this.isOverdue(b) ? 0 : 1 : b[column];
      const comparison = typeof first === 'string'
        ? first.localeCompare(String(second), 'pt-BR', { sensitivity: 'base' })
        : Number(first) - Number(second);
      return (comparison || a.id.localeCompare(b.id)) * direction;
    });
  });

  ngOnInit(): void { this.load(); }

  load(): void {
    this.loading.set(true);
    this.api.dashboard().subscribe({
      next: data => { this.data.set(data); this.loading.set(false); },
      error: () => { this.error.set('Não foi possível carregar sua visão geral.'); this.loading.set(false); },
    });
  }

  pay(item: Installment): void {
    this.payingId.set(item.id);
    this.api.pay(item.id).subscribe({
      next: () => { this.payingId.set(''); this.load(); },
      error: () => { this.payingId.set(''); this.error.set('Não foi possível marcar a parcela como paga.'); },
    });
  }

  sortBy(column: SortColumn): void {
    if (this.sortColumn() === column) {
      this.sortDirection.update(direction => direction === 'asc' ? 'desc' : 'asc');
    } else {
      this.sortColumn.set(column);
      this.sortDirection.set('asc');
    }
  }

  sortIcon(column: SortColumn): string {
    if (this.sortColumn() !== column) return '↕';
    return this.sortDirection() === 'asc' ? '↑' : '↓';
  }

  ariaSort(column: SortColumn): string {
    if (this.sortColumn() !== column) return 'none';
    return this.sortDirection() === 'asc' ? 'ascending' : 'descending';
  }

  isOverdue(item: Installment): boolean {
    return item.status === 'PENDING' && new Date(`${item.dueDate}T00:00:00`) < new Date(new Date().toDateString());
  }
}
