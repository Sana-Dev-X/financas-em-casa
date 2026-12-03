import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ApiService } from '../core/api.service';
import { categoryLabel, recurrenceLabel } from '../core/labels';
import { Bill, Category, CreateBill, Recurrence, UpdateBill } from '../core/models';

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
  readonly editingId = signal('');
  readonly expandedId = signal('');
  readonly payingId = signal('');
  readonly error = signal('');
  readonly notice = signal('');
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
    portalLink: this.fb.nonNullable.control('', Validators.maxLength(500)),
    targetUserEmail: this.fb.nonNullable.control('', [Validators.email, Validators.maxLength(160)]),
  });

  ngOnInit(): void { this.load(); }

  load(): void {
    this.api.bills().subscribe({
      next: bills => { this.bills.set(bills); this.loading.set(false); },
      error: () => { this.loading.set(false); this.error.set('Não foi possível carregar as contas.'); },
    });
  }

  openCreate(): void {
    this.editingId.set('');
    this.resetForm();
    this.showForm.set(true);
    this.error.set('');
    this.notice.set('');
  }

  edit(bill: Bill): void {
    this.editingId.set(bill.id);
    this.form.reset({
      name: bill.name,
      description: bill.description ?? '',
      category: bill.category,
      amount: bill.amount,
      firstDueDate: bill.firstDueDate,
      recurrence: bill.recurrence,
      totalInstallments: bill.totalInstallments,
      portalLink: bill.portalLink ?? '',
      targetUserEmail: '',
    });
    this.showForm.set(true);
    this.expandedId.set(bill.id);
    this.error.set('');
    this.notice.set('');
  }

  closeForm(): void {
    this.showForm.set(false);
    this.editingId.set('');
    this.error.set('');
  }

  submit(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const value = this.form.getRawValue();
    const base: UpdateBill = {
      name: value.name,
      description: value.description.trim() || null,
      category: value.category,
      amount: value.amount,
      firstDueDate: value.firstDueDate,
      recurrence: value.recurrence,
      totalInstallments: value.recurrence === 'NONE' && !value.totalInstallments ? 1 : value.totalInstallments,
      portalLink: value.portalLink.trim() || null,
    };
    const editing = this.editingId();
    const payload: CreateBill = { ...base, targetUserEmail: value.targetUserEmail.trim() || null };
    this.saving.set(true);
    const request = editing ? this.api.updateBill(editing, base) : this.api.createBill(payload);
    request.subscribe({
      next: bill => {
        this.saving.set(false);
        this.showForm.set(false);
        this.editingId.set('');
        this.notice.set(bill.approvalStatus === 'PENDING_APPROVAL'
          ? `Solicitação enviada. ${bill.ownerName} precisa aprovar a conta.`
          : editing ? 'Conta atualizada. As parcelas pagas foram preservadas.' : 'Conta cadastrada com sucesso.');
        this.resetForm();
        this.load();
      },
      error: error => { this.saving.set(false); this.error.set(error.error?.message ?? 'Não foi possível salvar a conta.'); },
    });
  }

  pay(installmentId: string): void {
    this.payingId.set(installmentId);
    this.api.pay(installmentId).subscribe({
      next: () => { this.payingId.set(''); this.load(); },
      error: () => { this.payingId.set(''); this.error.set('Não foi possível atualizar a parcela.'); },
    });
  }

  delete(bill: Bill): void {
    if (!confirm(`Excluir “${bill.name}” e todas as suas parcelas?`)) return;
    this.api.deleteBill(bill.id).subscribe({
      next: () => this.load(),
      error: () => this.error.set('Não foi possível excluir a conta.'),
    });
  }

  isOverdue(date: string, status: string): boolean {
    return status === 'PENDING' && new Date(`${date}T00:00:00`) < new Date(new Date().toDateString());
  }

  private resetForm(): void {
    this.form.reset({
      name: '', description: '', category: 'HOUSING', amount: 0, firstDueDate: '', recurrence: 'MONTHLY',
      totalInstallments: 1, portalLink: '', targetUserEmail: '',
    });
  }
}
