import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { Dashboard, Installment } from '../core/models';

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

  isOverdue(item: Installment): boolean {
    return item.status === 'PENDING' && new Date(`${item.dueDate}T00:00:00`) < new Date(new Date().toDateString());
  }
}
