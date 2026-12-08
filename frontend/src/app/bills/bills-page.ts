import { CurrencyPipe, DatePipe, NgTemplateOutlet } from '@angular/common';
import { Component, HostListener, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ApiService } from '../core/api.service';
import { AuditTrail } from '../core/audit-trail';
import { DeletedHistory } from '../core/deleted-history';
import { categoryLabel, recurrenceLabel } from '../core/labels';
import { AuditLog, Bill, BillVisibility, Category, CreateBill, Installment, Recurrence, UpdateBill } from '../core/models';

type SortColumn = 'number' | 'dueDate' | 'amount' | 'status';
type StatusFilter = 'ALL' | 'PENDING' | 'PAID' | 'OVERDUE';

@Component({
  selector: 'app-bills-page',
  imports: [CurrencyPipe, DatePipe, NgTemplateOutlet, ReactiveFormsModule, AuditTrail, DeletedHistory],
  templateUrl: './bills-page.html',
  styleUrls: ['./bills-page.scss', './bills-filters.scss', './bills-integrity.scss'],
})
export class BillsPage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly fb = inject(FormBuilder);
  readonly bills = signal<Bill[]>([]);
  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly showForm = signal(false);
  readonly showEditModal = signal(false);
  readonly showFilters = signal(false);
  readonly showDeletedHistory = signal(false);
  readonly editingId = signal('');
  readonly expandedId = signal('');
  readonly payingId = signal('');
  readonly busyBillId = signal('');
  readonly error = signal('');
  readonly notice = signal('');
  readonly search = signal('');
  readonly visibility = signal<BillVisibility>('ACTIVE');
  readonly categoryFilter = signal<'ALL' | Category>('ALL');
  readonly recurrenceFilter = signal<'ALL' | Recurrence>('ALL');
  readonly statusFilter = signal<StatusFilter>('ALL');
  readonly dueFrom = signal('');
  readonly dueTo = signal('');
  readonly sortColumn = signal<SortColumn>('dueDate');
  readonly sortDirection = signal<'asc' | 'desc'>('asc');
  readonly historyBill = signal<Bill | null>(null);
  readonly auditLogs = signal<AuditLog[]>([]);
  readonly historyLoading = signal(false);
  readonly historyError = signal('');
  readonly transferTarget = signal<Bill | null>(null);
  readonly transferring = signal(false);
  readonly categoryLabel = categoryLabel;
  readonly recurrenceLabel = recurrenceLabel;
  readonly categories: Category[] = ['HOUSING', 'UTILITIES', 'TRANSPORT', 'FOOD', 'HEALTH', 'EDUCATION', 'LEISURE', 'OTHER'];
  readonly recurrences: Recurrence[] = ['NONE', 'WEEKLY', 'MONTHLY', 'YEARLY'];
  readonly hasActiveFilters = computed(() => Boolean(this.search() || this.categoryFilter() !== 'ALL'
    || this.recurrenceFilter() !== 'ALL' || this.statusFilter() !== 'ALL' || this.dueFrom() || this.dueTo()));
  readonly filteredBills = computed(() => this.bills().filter(bill => {
    const term = this.search().trim().toLocaleLowerCase();
    const matchesTerm = !term || `${bill.name} ${bill.description ?? ''}`.toLocaleLowerCase().includes(term);
    const matchesCategory = this.categoryFilter() === 'ALL' || bill.category === this.categoryFilter();
    const matchesRecurrence = this.recurrenceFilter() === 'ALL' || bill.recurrence === this.recurrenceFilter();
    const hasInstallmentFilters = this.statusFilter() !== 'ALL' || Boolean(this.dueFrom() || this.dueTo());
    return matchesTerm && matchesCategory && matchesRecurrence
      && (!hasInstallmentFilters || bill.installments.some(item => this.matchesInstallmentFilters(item)));
  }));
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
  readonly transferForm = this.fb.group({
    targetUserEmail: this.fb.nonNullable.control('', [Validators.required, Validators.email, Validators.maxLength(160)]),
  });

  ngOnInit(): void { this.load(); }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.showEditModal()) this.closeEdit();
    if (this.transferTarget()) this.closeTransfer();
    if (this.showDeletedHistory()) this.showDeletedHistory.set(false);
  }

  load(): void {
    this.api.bills(this.visibility()).subscribe({
      next: bills => { this.bills.set(bills); this.loading.set(false); },
      error: () => { this.loading.set(false); this.error.set('Não foi possível carregar as contas.'); },
    });
  }

  changeVisibility(visibility: BillVisibility): void {
    if (this.visibility() === visibility) return;
    this.visibility.set(visibility);
    this.bills.set([]);
    this.expandedId.set('');
    this.error.set('');
    this.loading.set(true);
    this.load();
  }

  openCreate(): void {
    this.editingId.set('');
    this.showEditModal.set(false);
    this.resetForm();
    this.showForm.set(true);
    this.error.set('');
    this.notice.set('');
  }

  edit(bill: Bill): void {
    this.editingId.set(bill.id);
    this.form.reset({
      name: bill.name, description: bill.description ?? '', category: bill.category, amount: bill.amount,
      firstDueDate: bill.firstDueDate, recurrence: bill.recurrence, totalInstallments: bill.totalInstallments,
      portalLink: bill.portalLink ?? '', targetUserEmail: '',
    });
    this.showForm.set(false);
    this.showEditModal.set(true);
    this.error.set('');
    this.notice.set('');
  }

  closeForm(): void { this.showForm.set(false); this.error.set(''); }

  closeEdit(): void {
    this.showEditModal.set(false);
    this.editingId.set('');
    this.error.set('');
  }

  submit(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const value = this.form.getRawValue();
    const base: UpdateBill = {
      name: value.name, description: value.description.trim() || null, category: value.category,
      amount: value.amount, firstDueDate: value.firstDueDate, recurrence: value.recurrence,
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
        this.showEditModal.set(false);
        this.editingId.set('');
        this.notice.set(bill.approvalStatus === 'PENDING_APPROVAL'
          ? `Solicitação enviada. ${bill.ownerName} precisa aprovar a conta.`
          : editing ? 'Conta atualizada. A alteração foi registrada no histórico.' : 'Conta cadastrada com sucesso.');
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

  reversePayment(installment: Installment): void {
    if (!confirm(`Estornar o pagamento da parcela #${installment.number}? O valor voltará para as pendências.`)) return;
    this.payingId.set(installment.id);
    this.api.reversePayment(installment.id).subscribe({
      next: () => {
        this.payingId.set('');
        this.notice.set('Pagamento estornado. A operação foi registrada no histórico.');
        this.load();
      },
      error: error => {
        this.payingId.set('');
        this.error.set(error.error?.message ?? 'Não foi possível estornar o pagamento.');
      },
    });
  }

  toggleArchive(bill: Bill): void {
    const archiving = !bill.archivedAt;
    if (archiving && !confirm(`Arquivar “${bill.name}”? As pendências sairão dos dashboards, mas o histórico será preservado.`)) return;
    this.busyBillId.set(bill.id);
    const request = archiving ? this.api.archiveBill(bill.id) : this.api.unarchiveBill(bill.id);
    request.subscribe({
      next: () => {
        this.busyBillId.set('');
        this.notice.set(archiving ? 'Conta arquivada com histórico preservado.' : 'Conta desarquivada. As pendências voltaram aos dashboards.');
        this.load();
      },
      error: error => {
        this.busyBillId.set('');
        this.error.set(error.error?.message ?? 'Não foi possível alterar o arquivamento da conta.');
      },
    });
  }

  delete(bill: Bill): void {
    if (!confirm(`Excluir “${bill.name}” e todas as suas parcelas? O histórico de auditoria será preservado.`)) return;
    this.api.deleteBill(bill.id).subscribe({
      next: () => this.load(),
      error: error => this.error.set(error.error?.message ?? 'Não foi possível excluir a conta.'),
    });
  }

  openHistory(bill: Bill): void {
    this.historyBill.set(bill);
    this.auditLogs.set([]);
    this.historyError.set('');
    this.historyLoading.set(true);
    this.api.auditTrail('BILL', bill.id).subscribe({
      next: logs => { this.auditLogs.set(logs); this.historyLoading.set(false); },
      error: () => { this.historyLoading.set(false); this.historyError.set('Não foi possível carregar o histórico.'); },
    });
  }

  closeHistory(): void { this.historyBill.set(null); this.auditLogs.set([]); }

  openTransfer(bill: Bill): void {
    this.transferForm.reset({ targetUserEmail: '' });
    this.transferTarget.set(bill);
    this.error.set('');
  }

  closeTransfer(): void { this.transferTarget.set(null); this.error.set(''); }

  submitTransfer(): void {
    if (this.transferForm.invalid) { this.transferForm.markAllAsTouched(); return; }
    const bill = this.transferTarget();
    if (!bill) return;
    const email = this.transferForm.getRawValue().targetUserEmail.trim();
    this.transferring.set(true);
    this.api.transferBill(bill.id, email).subscribe({
      next: response => {
        this.transferring.set(false);
        this.closeTransfer();
        this.notice.set(`Transferência enviada. ${response.transferRecipientName} precisa aprovar para assumir a conta.`);
        this.load();
      },
      error: error => {
        this.transferring.set(false);
        this.error.set(error.error?.message ?? 'Não foi possível solicitar a transferência.');
      },
    });
  }

  clearFilters(): void {
    this.search.set('');
    this.categoryFilter.set('ALL');
    this.recurrenceFilter.set('ALL');
    this.statusFilter.set('ALL');
    this.dueFrom.set('');
    this.dueTo.set('');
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

  visibleInstallments(bill: Bill): Installment[] {
    const direction = this.sortDirection() === 'asc' ? 1 : -1;
    const column = this.sortColumn();
    return bill.installments.filter(item => this.matchesInstallmentFilters(item)).sort((a, b) => {
      const first = column === 'status' ? this.statusWeight(a) : a[column];
      const second = column === 'status' ? this.statusWeight(b) : b[column];
      return (typeof first === 'string' ? first.localeCompare(String(second)) : Number(first) - Number(second)) * direction;
    });
  }

  isOverdue(date: string, status: string): boolean {
    return status === 'PENDING' && new Date(`${date}T00:00:00`) < new Date(new Date().toDateString());
  }

  private matchesInstallmentFilters(item: Installment): boolean {
    const status = this.statusFilter();
    const matchesStatus = status === 'ALL' || (status === 'PAID' && item.status === 'PAID')
      || (status === 'PENDING' && item.status === 'PENDING' && !this.isOverdue(item.dueDate, item.status))
      || (status === 'OVERDUE' && this.isOverdue(item.dueDate, item.status));
    const matchesFrom = !this.dueFrom() || item.dueDate >= this.dueFrom();
    const matchesTo = !this.dueTo() || item.dueDate <= this.dueTo();
    return matchesStatus && matchesFrom && matchesTo;
  }

  private statusWeight(item: Installment): number {
    if (item.status === 'PAID') return 2;
    return this.isOverdue(item.dueDate, item.status) ? 0 : 1;
  }

  private resetForm(): void {
    this.form.reset({
      name: '', description: '', category: 'HOUSING', amount: 0, firstDueDate: '', recurrence: 'MONTHLY',
      totalInstallments: 1, portalLink: '', targetUserEmail: '',
    });
  }
}
