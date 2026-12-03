import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ApiService } from '../core/api.service';
import { Income, IncomeEditScope, IncomeInput, IncomeRecurrence, IncomeType, UpdateIncome } from '../core/models';

@Component({
  selector: 'app-incomes-page',
  imports: [CurrencyPipe, DatePipe, ReactiveFormsModule],
  templateUrl: './incomes-page.html',
  styleUrl: './incomes-page.scss',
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
  readonly editingId = signal('');
  readonly editingSeriesId = signal('');
  readonly busyId = signal('');
  readonly error = signal('');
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

  load(): void {
    this.api.incomes().subscribe({
      next: incomes => { this.incomes.set(incomes); this.loading.set(false); },
      error: () => { this.loading.set(false); this.error.set('Não foi possível carregar as receitas.'); },
    });
  }

  openCreate(): void {
    this.editingId.set('');
    this.editingSeriesId.set('');
    this.resetForm();
    this.showForm.set(true);
    this.error.set('');
  }

  edit(income: Income): void {
    if (income.received) return;
    this.editingId.set(income.id);
    this.editingSeriesId.set(income.seriesId ?? '');
    this.form.reset({ description: income.description, type: income.type, amount: income.amount,
      receiptDate: income.receiptDate, recurrence: income.recurrence, scope: 'OCCURRENCE' });
    this.form.controls.recurrence.disable();
    this.showForm.set(true);
    this.error.set('');
  }

  closeForm(): void { this.showForm.set(false); this.editingId.set(''); this.editingSeriesId.set(''); }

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
        next: () => this.onSaved(),
        error: error => this.onSaveError(error),
      });
    } else {
      this.api.createIncome(payload).subscribe({ next: () => this.onSaved(), error: error => this.onSaveError(error) });
    }
  }

  receive(income: Income): void {
    this.busyId.set(income.id);
    this.api.receiveIncome(income.id).subscribe({
      next: () => { this.busyId.set(''); this.load(); },
      error: () => { this.busyId.set(''); this.error.set('Não foi possível registrar o recebimento.'); },
    });
  }

  delete(income: Income): void {
    const message = income.seriesId
      ? `Excluir somente a ocorrência de ${income.receiptDate} da série “${income.description}”?`
      : `Excluir a receita “${income.description}”?`;
    if (!confirm(message)) return;
    this.api.deleteIncome(income.id).subscribe({
      next: () => this.load(),
      error: error => this.error.set(error.error?.message ?? 'Não foi possível excluir a receita.'),
    });
  }

  private onSaved(): void {
    this.saving.set(false);
    this.closeForm();
    this.resetForm();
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
