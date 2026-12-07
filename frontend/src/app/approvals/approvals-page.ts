import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { ApiService } from '../core/api.service';
import { categoryLabel, recurrenceLabel } from '../core/labels';
import { ApprovalStatus, Bill, TransferStatus } from '../core/models';

@Component({
  selector: 'app-approvals-page',
  imports: [CurrencyPipe, DatePipe, RouterLink],
  templateUrl: './approvals-page.html',
  styleUrl: './approvals-page.scss',
})
export class ApprovalsPage implements OnInit {
  private readonly api = inject(ApiService);
  readonly incoming = signal<Bill[]>([]);
  readonly outgoing = signal<Bill[]>([]);
  readonly loading = signal(true);
  readonly busyId = signal('');
  readonly error = signal('');
  readonly categoryLabel = categoryLabel;
  readonly recurrenceLabel = recurrenceLabel;

  ngOnInit(): void { this.load(); }

  load(): void {
    this.loading.set(true);
    forkJoin({ incoming: this.api.incomingBills(), outgoing: this.api.outgoingBills() }).subscribe({
      next: result => {
        this.incoming.set(result.incoming);
        this.outgoing.set(result.outgoing);
        this.loading.set(false);
      },
      error: () => { this.loading.set(false); this.error.set('Não foi possível carregar as solicitações.'); },
    });
  }

  isTransfer(bill: Bill): boolean { return bill.transferStatus === 'PENDING_APPROVAL'; }

  approve(bill: Bill): void { this.respond(bill, true); }

  reject(bill: Bill): void {
    const message = this.isTransfer(bill)
      ? `Rejeitar a transferência da conta “${bill.name}”? Ela permanecerá com ${bill.ownerName}.`
      : `Rejeitar a conta “${bill.name}”?`;
    if (!confirm(message)) return;
    this.respond(bill, false);
  }

  statusLabel(status: ApprovalStatus | TransferStatus | null): string {
    return status === 'APPROVED' ? 'Aprovada' : status === 'REJECTED' ? 'Rejeitada' : 'Aguardando aprovação';
  }

  private respond(bill: Bill, approved: boolean): void {
    this.busyId.set(bill.id);
    this.error.set('');
    const transfer = this.isTransfer(bill);
    const request = transfer
      ? approved ? this.api.approveTransfer(bill.id) : this.api.rejectTransfer(bill.id)
      : approved ? this.api.approveBill(bill.id) : this.api.rejectBill(bill.id);
    request.subscribe({
      next: () => { this.busyId.set(''); this.load(); },
      error: error => {
        this.busyId.set('');
        this.error.set(error.error?.message ?? 'Não foi possível responder à solicitação.');
      },
    });
  }
}
