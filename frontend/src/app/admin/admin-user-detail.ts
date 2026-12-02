import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { ApiService } from '../core/api.service';
import { categoryLabel, recurrenceLabel } from '../core/labels';
import { Bill, Dashboard } from '../core/models';

@Component({ selector: 'app-admin-user-detail', imports: [CurrencyPipe, DatePipe, RouterLink], templateUrl: './admin-user-detail.html' })
export class AdminUserDetail implements OnInit {
  private readonly api = inject(ApiService);
  private readonly route = inject(ActivatedRoute);
  readonly data = signal<Dashboard | null>(null);
  readonly bills = signal<Bill[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly expandedId = signal('');
  readonly categoryLabel = categoryLabel;
  readonly recurrenceLabel = recurrenceLabel;

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id') ?? '';
    forkJoin({ dashboard: this.api.adminUserDashboard(id), bills: this.api.adminUserBills(id) }).subscribe({
      next: result => { this.data.set(result.dashboard); this.bills.set(result.bills); this.loading.set(false); },
      error: () => { this.loading.set(false); this.error.set('Não foi possível carregar os detalhes deste usuário.'); },
    });
  }
}
