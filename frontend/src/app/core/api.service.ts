import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import {
  AdminDashboard, AuditLog, Bill, CreateBill, Dashboard, Income, IncomeInput, Installment, MonthlyReport, UpdateBill,
  UpdateIncome,
} from './models';

@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);
  private readonly url = environment.apiUrl;

  dashboard(): Observable<Dashboard> {
    return this.http.get<Dashboard>(`${this.url}/dashboard`);
  }

  bills(): Observable<Bill[]> {
    return this.http.get<Bill[]>(`${this.url}/bills`);
  }

  createBill(payload: CreateBill): Observable<Bill> {
    return this.http.post<Bill>(`${this.url}/bills`, payload);
  }

  updateBill(id: string, payload: UpdateBill): Observable<Bill> {
    return this.http.patch<Bill>(`${this.url}/bills/${id}`, payload);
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

  auditTrail(entityType: 'BILL' | 'INCOME', entityId: string): Observable<AuditLog[]> {
    return this.http.get<AuditLog[]>(`${this.url}/audit/${entityType}/${entityId}`);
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
