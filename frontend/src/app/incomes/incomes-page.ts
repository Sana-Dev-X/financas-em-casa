import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ApiService } from '../core/api.service';
import { Income, IncomeInput, IncomeRecurrence, IncomeType } from '../core/models';

@Component({
  selector: 'app-incomes-page',
  imports: [CurrencyPipe, DatePipe, ReactiveFormsModule],
  templateUrl: './incomes-page.html',
  styleUrl: './incomes-page.scss',
})
export class IncomesPage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly fb = inject(FormBuilder);
  readonly incomes = signal<Income[]>([]);
  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly showForm = signal(false);
  readonly editingId = signal('');
  readonly busyId = signal('');
  readonly error = signal('');
  readonly expectedTotal = computed(() => this.incomes().filter(item => !item.received).reduce((total, item) => total + item.amount, 0));
  readonly receivedTotal = computed(() => this.incomes().filter(item => item.received).reduce((total, item) => total + item.amount, 0));
  readonly form = this.fb.group({
    description: this.fb.nonNullable.control('', [Validators.required, Validators.maxLength(120)]),
    type: this.fb.nonNullable.control<IncomeType>('SALARY', Validators.required),
    amount: this.fb.nonNullable.control(0, [Validators.required, Validators.min(0.01)]),
    receiptDate: this.fb.nonNullable.control('', Validators.required),
    recurrence: this.fb.nonNullable.control<IncomeRecurrence>('NONE', Validators.required),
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
    this.resetForm();
    this.showForm.set(true);
    this.error.set('');
  }

  edit(income: Income): void {
    if (income.received) return;
    this.editingId.set(income.id);
    this.form.reset({ description: income.description, type: income.type, amount: income.amount,
      receiptDate: income.receiptDate, recurrence: income.recurrence });
    this.showForm.set(true);
    this.error.set('');
  }

  closeForm(): void { this.showForm.set(false); this.editingId.set(''); }

  submit(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const payload: IncomeInput = this.form.getRawValue();
    const editing = this.editingId();
    this.saving.set(true);
    const request = editing ? this.api.updateIncome(editing, payload) : this.api.createIncome(payload);
    request.subscribe({
      next: () => { this.saving.set(false); this.closeForm(); this.resetForm(); this.load(); },
      error: error => { this.saving.set(false); this.error.set(error.error?.message ?? 'Não foi possível salvar a receita.'); },
    });
  }

  receive(income: Income): void {
    this.busyId.set(income.id);
    this.api.receiveIncome(income.id).subscribe({
      next: () => { this.busyId.set(''); this.load(); },
      error: () => { this.busyId.set(''); this.error.set('Não foi possível registrar o recebimento.'); },
    });
  }

  delete(income: Income): void {
    if (!confirm(`Excluir a receita “${income.description}”?`)) return;
    this.api.deleteIncome(income.id).subscribe({
      next: () => this.load(),
      error: error => this.error.set(error.error?.message ?? 'Não foi possível excluir a receita.'),
    });
  }

  private resetForm(): void {
    this.form.reset({ description: '', type: 'SALARY', amount: 0, receiptDate: '', recurrence: 'NONE' });
  }
}
