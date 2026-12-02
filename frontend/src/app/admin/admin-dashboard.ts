import { CurrencyPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { AdminDashboard } from '../core/models';

@Component({ selector: 'app-admin-dashboard', imports: [CurrencyPipe, RouterLink], templateUrl: './admin-dashboard.html' })
export class AdminDashboardPage implements OnInit {
  private readonly api = inject(ApiService);
  readonly data = signal<AdminDashboard | null>(null);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly search = signal('');
  readonly filteredUsers = computed(() => {
    const term = this.search().toLowerCase().trim();
    return (this.data()?.users ?? []).filter(user => !term || `${user.name} ${user.email}`.toLowerCase().includes(term));
  });

  ngOnInit(): void { this.load(); }
  load(): void {
    this.api.adminDashboard().subscribe({ next: data => { this.data.set(data); this.loading.set(false); }, error: () => { this.loading.set(false); this.error.set('Não foi possível carregar a visão administrativa.'); } });
  }
  updateSearch(event: Event): void { this.search.set((event.target as HTMLInputElement).value); }
}
