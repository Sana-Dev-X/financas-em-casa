import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { ApiService } from './api.service';
import { AuditTrail } from './audit-trail';
import { AuditEntityType, AuditLog, DeletedAuditEntry } from './models';

@Component({
  selector: 'app-deleted-history',
  imports: [DatePipe, AuditTrail],
  templateUrl: './deleted-history.html',
  styleUrls: ['./audit-trail.scss', './deleted-history.scss'],
})
export class DeletedHistory implements OnInit {
  private readonly api = inject(ApiService);
  readonly entityType = input.required<AuditEntityType>();
  readonly closed = output<void>();
  readonly entries = signal<DeletedAuditEntry[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly selectedId = signal('');
  readonly logs = signal<AuditLog[]>([]);
  readonly historyLoading = signal(false);
  readonly historyError = signal('');

  ngOnInit(): void {
    this.api.deletedAudit(this.entityType()).subscribe({
      next: entries => { this.entries.set(entries); this.loading.set(false); },
      error: () => { this.loading.set(false); this.error.set('Não foi possível carregar os registros excluídos.'); },
    });
  }

  open(entry: DeletedAuditEntry): void {
    this.selectedId.set(entry.entityId);
    this.logs.set([]);
    this.historyError.set('');
    this.historyLoading.set(true);
    this.api.auditTrail(this.entityType(), entry.entityId).subscribe({
      next: logs => { this.logs.set(logs); this.historyLoading.set(false); },
      error: () => { this.historyLoading.set(false); this.historyError.set('Não foi possível carregar o histórico.'); },
    });
  }

  closeHistory(): void {
    this.selectedId.set('');
    this.logs.set([]);
  }
}
