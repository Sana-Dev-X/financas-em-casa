import { DatePipe } from '@angular/common';
import { Component, HostListener, input, output } from '@angular/core';
import { AuditAction, AuditLog } from './models';

@Component({
  selector: 'app-audit-trail',
  imports: [DatePipe],
  templateUrl: './audit-trail.html',
  styleUrl: './audit-trail.scss',
})
export class AuditTrail {
  readonly title = input('Histórico de alterações');
  readonly logs = input<AuditLog[]>([]);
  readonly loading = input(false);
  readonly error = input('');
  readonly closed = output<void>();

  @HostListener('document:keydown.escape')
  onEscape(): void { this.closed.emit(); }

  actionLabel(action: AuditAction): string {
    const labels: Record<AuditAction, string> = {
      UPDATED: 'Alteração',
      DELETED: 'Exclusão',
      PAID: 'Pagamento',
      RECEIVED: 'Recebimento',
      TRANSFER_REQUESTED: 'Transferência solicitada',
      TRANSFER_APPROVED: 'Transferência aprovada',
      TRANSFER_REJECTED: 'Transferência rejeitada',
    };
    return labels[action];
  }
}
