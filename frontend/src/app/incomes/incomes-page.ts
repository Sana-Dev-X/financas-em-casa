import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, HostListener, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ApiService } from '../core/api.service';
import { AuditTrail } from '../core/audit-trail';
import { DeletedHistory } from '../core/deleted-history';
import { AuditLog, Income, IncomeEditScope, IncomeInput, IncomeRecurrence, IncomeType, UpdateIncome } from '../core/models';

type SortColumn = 'description' | 'type' | 'receiptDate' | 'recurrence' | 'amount' | 'status';

@Component({
  selector: 'app-incomes-page',
  imports: [CurrencyPipe, DatePipe, ReactiveFormsModule, AuditTrail, DeletedHistory],
  templateUrl: './incomes-page.html',
  styleUrls: ['./incomes-page.scss', './incomes-integrity.scss'],
})
export class IncomesPage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly fb = inject(FormBuilder);
  private readonly currentMonth = (() => {
    const now = new Date();
    return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`;
  })();
  readonly incomes = signal<Income[]>([]);
  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly showForm = signal(false);
  readonly showDeletedHistory = signal(false);
  readonly editingId = signal('');
  readonly editingSeriesId = signal('');
  readonly editingReceived = signal(false);
  readonly busyId = signal('');
  readonly error = signal('');
  readonly notice = signal('');
  readonly periodFrom = signal('');
  readonly periodTo = signal('');
  readonly sortColumn = signal<SortColumn>('receiptDate');
  readonly sortDirection = signal<'asc' | 'desc'>('desc');
  readonly historyIncome = signal<Income | null>(null);
  readonly auditLogs = signal<AuditLog[]>([]);
  readonly historyLoading = signal(false);
  readonly historyError = signal('');
  readonly periodError = computed(() => Boolean(this.periodFrom() && this.periodTo() && this.periodFrom() > this.periodTo()));
  readonly hasPeriodFilter = computed(() => Boolean(this.periodFrom() || this.periodTo()));
  readonly filteredIncomes = computed(() => {
    if (this.periodError()) return [];
    const from = this.periodFrom();
    const to = this.periodTo();
    const column = this.sortColumn();
    const direction = this.sortDirection() === 'asc' ? 1 : -1;
    return this.incomes().filter(item => (!from || item.receiptDate >= from) && (!to || item.receiptDate <= to))
      .sort((a, b) => {
        const first = column === 'status' ? Number(a.received) : a[column];
        const second = column === 'status' ? Number(b.received) : b[column];
        const comparison = typeof first === 'string'
          ? first.localeCompare(String(second), 'pt-BR', { sensitivity: 'base' })
          : Number(first) - Number(second);
        return (comparison || a.id.localeCompare(b.id)) * direction;
      });
  });
  readonly expectedTotal = computed(() => this.incomes()
    .filter(item => !item.received && item.receiptDate.startsWith(this.currentMonth))
    .reduce((total, item) => total + item.amount, 0));
  readonly receivedTotal = computed(() => this.incomes().filter(item => item.received).reduce((total, item) => total + item.amount, 0));
  readonly form = this.fb.group({
    description: this.fb.nonNullable.control('', [Validators.required, Validators.maxLength(120)]),
    type: this.fb.nonNullable.control<IncomeType>('SALARY', Validators.required),
    amount: this.fb.nonNullable.control(0, [Validators.required, Validators.min(0.01)]),
    receiptDate: this.fb.nonNullable.control('', Validators.required),
    recurrence: this.fb.nonNullable.control<IncomeRecurrence>('NONE', Validators.required),
    scope: this.fb.nonNullable.control<IncomeEditScope>('OCCURRENCE', Validators.required),
  });

  ngOnInit(): void { this.load(); }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.showDeletedHistory()) this.showDeletedHistory.set(false);
  }

  load(): void {
    this.api.incomes().subscribe({
      next: incomes => { this.incomes.set(incomes); this.loading.set(false); },
      error: () => { this.loading.set(false); this.error.set('Não foi possível carregar as receitas.'); },
    });
  }

  openCreate(): void {
    this.editingId.set('');
    this.editingSeriesId.set('');
    this.editingReceived.set(false);
    this.resetForm();
    this.showForm.set(true);
    this.error.set('');
    this.notice.set('');
  }

  edit(income: Income): void {
    this.editingId.set(income.id);
    this.editingSeriesId.set(income.seriesId ?? '');
    this.editingReceived.set(income.received);
    this.form.reset({ description: income.description, type: income.type, amount: income.amount,
      receiptDate: income.receiptDate, recurrence: income.recurrence, scope: 'OCCURRENCE' });
    this.form.controls.recurrence.disable();
    this.showForm.set(true);
    this.error.set('');
    this.notice.set('');
  }

  closeForm(): void {
    this.showForm.set(false);
    this.editingId.set('');
    this.editingSeriesId.set('');
    this.editingReceived.set(false);
  }

  submit(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const value = this.form.getRawValue();
    const payload: IncomeInput = {
      description: value.description, type: value.type, amount: value.amount,
      receiptDate: value.receiptDate, recurrence: value.recurrence,
    };
    const editing = this.editingId();
    this.saving.set(true);
    if (editing) {
      const update: UpdateIncome = { ...payload, scope: value.scope };
      this.api.updateIncome(editing, update).subscribe({
        next: () => this.onSaved(this.editingReceived() ? 'Receita atualizada. O recebimento foi preservado e a alteração registrada.' : 'Receita atualizada.'),
        error: error => this.onSaveError(error),
      });
    } else {
      this.api.createIncome(payload).subscribe({ next: () => this.onSaved('Receita cadastrada.'), error: error => this.onSaveError(error) });
    }
  }

  receive(income: Income): void {
    this.busyId.set(income.id);
    this.api.receiveIncome(income.id).subscribe({
      next: () => { this.busyId.set(''); this.load(); },
      error: () => { this.busyId.set(''); this.error.set('Não foi possível registrar o recebimento.'); },
    });
  }

  reverse(income: Income): void {
    if (!confirm(`Estornar o recebimento de “${income.description}”? A entrada voltará para as receitas previstas.`)) return;
    this.busyId.set(income.id);
    this.api.reverseReceipt(income.id).subscribe({
      next: () => {
        this.busyId.set('');
        this.notice.set('Recebimento estornado. A operação foi registrada no histórico.');
        this.load();
      },
      error: error => {
        this.busyId.set('');
        this.error.set(error.error?.message ?? 'Não foi possível estornar o recebimento.');
      },
    });
  }

  delete(income: Income): void {
    const base = income.seriesId
      ? `Excluir somente a ocorrência de ${income.receiptDate} da série “${income.description}”?`
      : `Excluir a receita “${income.description}”?`;
    const message = income.received ? `${base} O recebimento sairá dos totais, mas a exclusão ficará registrada.` : base;
    if (!confirm(message)) return;
    this.api.deleteIncome(income.id).subscribe({
      next: () => { this.notice.set('Receita excluída. O evento foi registrado no histórico.'); this.load(); },
      error: error => this.error.set(error.error?.message ?? 'Não foi possível excluir a receita.'),
    });
  }

  openHistory(income: Income): void {
    this.historyIncome.set(income);
    this.auditLogs.set([]);
    this.historyError.set('');
    this.historyLoading.set(true);
    this.api.auditTrail('INCOME', income.id).subscribe({
      next: logs => { this.auditLogs.set(logs); this.historyLoading.set(false); },
      error: () => { this.historyLoading.set(false); this.historyError.set('Não foi possível carregar o histórico.'); },
    });
  }

  closeHistory(): void { this.historyIncome.set(null); this.auditLogs.set([]); }

  clearPeriod(): void { this.periodFrom.set(''); this.periodTo.set(''); }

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

  private onSaved(message: string): void {
    this.saving.set(false);
    this.closeForm();
    this.resetForm();
    this.notice.set(message);
    this.load();
  }

  private onSaveError(error: { error?: { message?: string } }): void {
    this.saving.set(false);
    this.error.set(error.error?.message ?? 'Não foi possível salvar a receita.');
  }

  private resetForm(): void {
    this.form.controls.recurrence.enable();
    this.form.reset({ description: '', type: 'SALARY', amount: 0, receiptDate: '', recurrence: 'NONE', scope: 'OCCURRENCE' });
  }
}
