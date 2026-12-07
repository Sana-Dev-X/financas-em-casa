import { CurrencyPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ApiService } from '../core/api.service';
import { MonthlyReport } from '../core/models';

interface ChartPoint {
  x: number;
  y: number;
  value: number;
  label: string;
}

type SortColumn = keyof MonthlyReport;

@Component({
  selector: 'app-reports-page',
  imports: [CurrencyPipe, ReactiveFormsModule],
  templateUrl: './reports-page.html',
  styleUrl: './reports-page.scss',
})
export class ReportsPage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly fb = inject(FormBuilder);
  readonly data = signal<MonthlyReport[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly sortColumn = signal<SortColumn>('month');
  readonly sortDirection = signal<'asc' | 'desc'>('asc');
  readonly form = this.fb.group({
    from: this.fb.nonNullable.control(this.monthOffset(-5), Validators.required),
    to: this.fb.nonNullable.control(this.monthOffset(0), Validators.required),
  });
  readonly latest = computed(() => this.data().at(-1) ?? null);
  readonly sortedData = computed(() => {
    const column = this.sortColumn();
    const direction = this.sortDirection() === 'asc' ? 1 : -1;
    return [...this.data()].sort((a, b) => {
      const first = a[column];
      const second = b[column];
      const comparison = typeof first === 'string' ? first.localeCompare(String(second)) : first - Number(second);
      return (comparison || a.month.localeCompare(b.month)) * direction;
    });
  });
  readonly maxExpense = computed(() => Math.max(...this.data().map(item => item.paidExpenses), 0));
  readonly chartPoints = computed<ChartPoint[]>(() => {
    const items = this.data();
    const max = Math.max(...items.map(item => item.paidExpenses), 1);
    return items.map((item, index) => ({
      x: 65 + (items.length === 1 ? 320 : index * (640 / (items.length - 1))),
      y: 220 - (item.paidExpenses / max) * 170,
      value: item.paidExpenses,
      label: this.formatMonth(item.month),
    }));
  });
  readonly chartLine = computed(() => this.chartPoints().map((point, index) =>
    `${index === 0 ? 'M' : 'L'} ${point.x} ${point.y}`).join(' '));
  readonly chartArea = computed(() => {
    const points = this.chartPoints();
    if (!points.length) return '';
    return `${this.chartLine()} L ${points.at(-1)!.x} 220 L ${points[0].x} 220 Z`;
  });

  ngOnInit(): void { this.load(); }

  load(): void {
    if (this.form.invalid) return;
    const { from, to } = this.form.getRawValue();
    if (from > to) { this.error.set('O mês inicial deve vir antes do mês final.'); return; }
    this.loading.set(true);
    this.error.set('');
    this.api.monthlyReport(from, to).subscribe({
      next: data => { this.data.set(data); this.loading.set(false); },
      error: error => { this.loading.set(false); this.error.set(error.error?.message ?? 'Não foi possível carregar o relatório.'); },
    });
  }

  setPeriod(months: number): void {
    this.form.setValue({ from: this.monthOffset(-(months - 1)), to: this.monthOffset(0) });
    this.load();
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

  formatMonth(value: string): string {
    const [year, month] = value.split('-').map(Number);
    return new Date(year, month - 1, 1).toLocaleDateString('pt-BR', { month: 'short', year: '2-digit' }).replace('.', '');
  }

  private monthOffset(offset: number): string {
    const now = new Date();
    const date = new Date(now.getFullYear(), now.getMonth() + offset, 1);
    return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}`;
  }
}
