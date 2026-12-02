import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { AdminDashboard, Bill, CreateBill, Dashboard, Installment } from './models';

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

  deleteBill(id: string): Observable<void> {
    return this.http.delete<void>(`${this.url}/bills/${id}`);
  }

  pay(id: string): Observable<Installment> {
    return this.http.patch<Installment>(`${this.url}/installments/${id}/pay`, {});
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
