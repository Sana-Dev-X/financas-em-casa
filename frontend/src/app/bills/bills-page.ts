import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ApiService } from '../core/api.service';
import { categoryLabel, recurrenceLabel } from '../core/labels';
import { Bill, Category, CreateBill, Recurrence } from '../core/models';

@Component({
  selector: 'app-bills-page',
  imports: [CurrencyPipe, DatePipe, ReactiveFormsModule],
  templateUrl: './bills-page.html',
  styleUrl: './bills-page.scss',
})
export class BillsPage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly fb = inject(FormBuilder);
  readonly bills = signal<Bill[]>([]);
  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly showForm = signal(false);
  readonly expandedId = signal('');
  readonly payingId = signal('');
  readonly error = signal('');
  readonly categoryLabel = categoryLabel;
  readonly recurrenceLabel = recurrenceLabel;
  readonly categories: Category[] = ['HOUSING', 'UTILITIES', 'TRANSPORT', 'FOOD', 'HEALTH', 'EDUCATION', 'LEISURE', 'OTHER'];
  readonly recurrences: Recurrence[] = ['NONE', 'WEEKLY', 'MONTHLY', 'YEARLY'];
  readonly form = this.fb.group({
    name: this.fb.nonNullable.control('', [Validators.required, Validators.maxLength(120)]),
    description: this.fb.nonNullable.control('', Validators.maxLength(500)),
    category: this.fb.nonNullable.control<Category>('HOUSING', Validators.required),
    amount: this.fb.nonNullable.control(0, [Validators.required, Validators.min(0.01)]),
    firstDueDate: this.fb.nonNullable.control('', Validators.required),
    recurrence: this.fb.nonNullable.control<Recurrence>('MONTHLY', Validators.required),
    totalInstallments: this.fb.control<number | null>(1, [Validators.min(1), Validators.max(120)]),
  });

  ngOnInit(): void { this.load(); }

  load(): void {
    this.api.bills().subscribe({
      next: bills => { this.bills.set(bills); this.loading.set(false); },
      error: () => { this.loading.set(false); this.error.set('Não foi possível carregar as contas.'); },
    });
  }

  toggleForm(): void {
    this.showForm.update(value => !value);
    this.error.set('');
  }

  submit(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const value = this.form.getRawValue();
    const payload: CreateBill = {
      ...value,
      description: value.description.trim() || null,
      totalInstallments: value.recurrence === 'NONE' && !value.totalInstallments ? 1 : value.totalInstallments,
    };
    this.saving.set(true);
    this.api.createBill(payload).subscribe({
      next: () => {
        this.saving.set(false); this.showForm.set(false);
        this.form.reset({ name: '', description: '', category: 'HOUSING', amount: 0, firstDueDate: '', recurrence: 'MONTHLY', totalInstallments: 1 });
        this.load();
      },
      error: error => { this.saving.set(false); this.error.set(error.error?.message ?? 'Não foi possível cadastrar a conta.'); },
    });
  }

  pay(bill: Bill, installmentId: string): void {
    this.payingId.set(installmentId);
    this.api.pay(installmentId).subscribe({
      next: () => { this.payingId.set(''); this.load(); },
      error: () => { this.payingId.set(''); this.error.set('Não foi possível atualizar a parcela.'); },
    });
  }

  delete(bill: Bill): void {
    if (!confirm(`Excluir “${bill.name}” e todas as suas parcelas?`)) return;
    this.api.deleteBill(bill.id).subscribe({ next: () => this.load(), error: () => this.error.set('Não foi possível excluir a conta.') });
  }

  isOverdue(date: string, status: string): boolean {
    return status === 'PENDING' && new Date(`${date}T00:00:00`) < new Date(new Date().toDateString());
  }
}
