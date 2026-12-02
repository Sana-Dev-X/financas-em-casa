export type Role = 'BASIC' | 'ADMIN';
export type Category = 'HOUSING' | 'UTILITIES' | 'TRANSPORT' | 'FOOD' | 'HEALTH' | 'EDUCATION' | 'LEISURE' | 'OTHER';
export type Recurrence = 'NONE' | 'WEEKLY' | 'MONTHLY' | 'YEARLY';
export type InstallmentStatus = 'PENDING' | 'PAID';

export interface User {
  id: string;
  name: string;
  email: string;
  role: Role;
}

export interface AuthResponse {
  token: string;
  expiresAt: string;
  user: User;
}

export interface Installment {
  id: string;
  billId: string;
  billName: string;
  ownerId: string;
  ownerName: string;
  number: number;
  dueDate: string;
  amount: number;
  status: InstallmentStatus;
  paidAt: string | null;
}

export interface Bill {
  id: string;
  ownerId: string;
  ownerName: string;
  name: string;
  description: string | null;
  category: Category;
  amount: number;
  firstDueDate: string;
  recurrence: Recurrence;
  totalInstallments: number | null;
  paidInstallments: number;
  pendingInstallments: number;
  pendingAmount: number;
  installments: Installment[];
}

export interface CreateBill {
  name: string;
  description: string | null;
  category: Category;
  amount: number;
  firstDueDate: string;
  recurrence: Recurrence;
  totalInstallments: number | null;
}

export interface Dashboard {
  pendingTotal: number;
  overdueTotal: number;
  paidThisMonth: number;
  pendingCount: number;
  overdueCount: number;
  upcomingInstallments: Installment[];
}

export interface UserSummary {
  id: string;
  name: string;
  email: string;
  role: Role;
  pendingTotal: number;
  overdueTotal: number;
  pendingCount: number;
}

export interface AdminDashboard {
  totalUsers: number;
  pendingTotal: number;
  overdueTotal: number;
  paidThisMonth: number;
  users: UserSummary[];
}

export interface ApiError {
  message: string;
}
