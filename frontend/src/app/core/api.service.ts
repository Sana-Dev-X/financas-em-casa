import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import {
  AdminDashboard, AuditEntityType, AuditLog, Bill, BillVisibility, CreateBill, Dashboard, DeletedAuditEntry, Income,
  IncomeInput, Installment, MonthlyReport, UpdateBill, UpdateIncome,
} from './models';

@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);
  private readonly url = environment.apiUrl;

  dashboard(): Observable<Dashboard> {
    return this.http.get<Dashboard>(`${this.url}/dashboard`);
  }

  bills(visibility: BillVisibility = 'ACTIVE'): Observable<Bill[]> {
    const params = new HttpParams().set('visibility', visibility);
    return this.http.get<Bill[]>(`${this.url}/bills`, { params });
  }

  createBill(payload: CreateBill): Observable<Bill> {
    return this.http.post<Bill>(`${this.url}/bills`, payload);
  }

  updateBill(id: string, payload: UpdateBill): Observable<Bill> {
    return this.http.patch<Bill>(`${this.url}/bills/${id}`, payload);
  }

  archiveBill(id: string): Observable<Bill> {
    return this.http.patch<Bill>(`${this.url}/bills/${id}/archive`, {});
  }

  unarchiveBill(id: string): Observable<Bill> {
    return this.http.patch<Bill>(`${this.url}/bills/${id}/unarchive`, {});
  }

  deleteBill(id: string): Observable<void> {
    return this.http.delete<void>(`${this.url}/bills/${id}`);
  }

  transferBill(id: string, targetUserEmail: string): Observable<Bill> {
    return this.http.post<Bill>(`${this.url}/bills/${id}/transfer`, { targetUserEmail });
  }

  approveTransfer(id: string): Observable<Bill> {
    return this.http.patch<Bill>(`${this.url}/bills/${id}/transfer/approve`, {});
  }

  rejectTransfer(id: string): Observable<Bill> {
    return this.http.patch<Bill>(`${this.url}/bills/${id}/transfer/reject`, {});
  }

  pay(id: string): Observable<Installment> {
    return this.http.patch<Installment>(`${this.url}/installments/${id}/pay`, {});
  }

  reversePayment(id: string): Observable<Installment> {
    return this.http.patch<Installment>(`${this.url}/installments/${id}/reverse`, {});
  }

  incomingBills(): Observable<Bill[]> {
    return this.http.get<Bill[]>(`${this.url}/bills/shared/incoming`);
  }

  outgoingBills(): Observable<Bill[]> {
    return this.http.get<Bill[]>(`${this.url}/bills/shared/outgoing`);
  }

  approveBill(id: string): Observable<Bill> {
    return this.http.patch<Bill>(`${this.url}/bills/${id}/approve`, {});
  }

  rejectBill(id: string): Observable<Bill> {
    return this.http.patch<Bill>(`${this.url}/bills/${id}/reject`, {});
  }

  auditTrail(entityType: AuditEntityType, entityId: string): Observable<AuditLog[]> {
    return this.http.get<AuditLog[]>(`${this.url}/audit/${entityType}/${entityId}`);
  }

  deletedAudit(entityType: AuditEntityType): Observable<DeletedAuditEntry[]> {
    return this.http.get<DeletedAuditEntry[]>(`${this.url}/audit/deleted/${entityType}`);
  }

  incomes(): Observable<Income[]> {
    return this.http.get<Income[]>(`${this.url}/incomes`);
  }

  createIncome(payload: IncomeInput): Observable<Income> {
    return this.http.post<Income>(`${this.url}/incomes`, payload);
  }

  updateIncome(id: string, payload: UpdateIncome): Observable<Income> {
    return this.http.patch<Income>(`${this.url}/incomes/${id}`, payload);
  }

  receiveIncome(id: string): Observable<Income> {
    return this.http.patch<Income>(`${this.url}/incomes/${id}/receive`, {});
  }

  reverseReceipt(id: string): Observable<Income> {
    return this.http.patch<Income>(`${this.url}/incomes/${id}/reverse`, {});
  }

  deleteIncome(id: string): Observable<void> {
    return this.http.delete<void>(`${this.url}/incomes/${id}`);
  }

  monthlyReport(from: string, to: string): Observable<MonthlyReport[]> {
    const params = new HttpParams().set('from', from).set('to', to);
    return this.http.get<MonthlyReport[]>(`${this.url}/reports/monthly`, { params });
  }

  adminDashboard(): Observable<AdminDashboard> {
    return this.http.get<AdminDashboard>(`${this.url}/admin/dashboard`);
  }

  adminUserDashboard(id: string): Observable<Dashboard> {
    return this.http.get<Dashboard>(`${this.url}/admin/users/${id}/dashboard`);
  }

  adminUserBills(id: string): Observable<Bill[]> {
    return this.http.get<Bill[]>(`${this.url}/admin/users/${id}/bills`);
  }
}
