export type Role = 'BASIC' | 'ADMIN';
export type Category = 'HOUSING' | 'UTILITIES' | 'TRANSPORT' | 'FOOD' | 'HEALTH' | 'EDUCATION' | 'LEISURE' | 'OTHER';
export type Recurrence = 'NONE' | 'WEEKLY' | 'MONTHLY' | 'YEARLY';
export type InstallmentStatus = 'PENDING' | 'PAID';
export type ApprovalStatus = 'PENDING_APPROVAL' | 'APPROVED' | 'REJECTED';
export type TransferStatus = 'PENDING_APPROVAL' | 'APPROVED' | 'REJECTED';
export type IncomeType = 'SALARY' | 'OTHER';
export type IncomeRecurrence = 'NONE' | 'MONTHLY';
export type IncomeEditScope = 'OCCURRENCE' | 'SERIES';
export type AuditAction = 'UPDATED' | 'DELETED' | 'PAID' | 'RECEIVED'
  | 'TRANSFER_REQUESTED' | 'TRANSFER_APPROVED' | 'TRANSFER_REJECTED'
  | 'ARCHIVED' | 'UNARCHIVED' | 'PAYMENT_REVERSED' | 'RECEIPT_REVERSED';
export type BillVisibility = 'ACTIVE' | 'ARCHIVED' | 'ALL';
export type AuditEntityType = 'BILL' | 'INCOME';

export interface DeletedAuditEntry {
  entityId: string;
  deletedAt: string;
  deletedBy: string;
  summary: string;
}

export interface AuditLog {
  id: string;
  entityType: 'BILL' | 'INCOME';
  entityId: string;
  action: AuditAction;
  actorName: string;
  summary: string;
  previousValues: string | null;
  currentValues: string | null;
  occurredAt: string;
}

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
  createdById: string;
  createdByName: string;
  approvalStatus: ApprovalStatus;
  respondedAt: string | null;
  name: string;
  description: string | null;
  portalLink: string | null;
  category: Category;
  amount: number;
  firstDueDate: string;
  recurrence: Recurrence;
  totalInstallments: number | null;
  paidInstallments: number;
  pendingInstallments: number;
  pendingAmount: number;
  transferRecipientId: string | null;
  transferRecipientName: string | null;
  transferRequestedById: string | null;
  transferRequestedByName: string | null;
  transferStatus: TransferStatus | null;
  transferRequestedAt: string | null;
  transferRespondedAt: string | null;
  archivedAt: string | null;
  installments: Installment[];
}

export interface UpdateBill {
  name: string;
  description: string | null;
  category: Category;
  amount: number;
  firstDueDate: string;
  recurrence: Recurrence;
  totalInstallments: number | null;
  portalLink: string | null;
}

export interface CreateBill extends UpdateBill {
  targetUserEmail: string | null;
}

export interface Income {
  id: string;
  seriesId: string | null;
  description: string;
  type: IncomeType;
  amount: number;
  receiptDate: string;
  recurrence: IncomeRecurrence;
  receivedAt: string | null;
  received: boolean;
}

export interface IncomeInput {
  description: string;
  type: IncomeType;
  amount: number;
  receiptDate: string;
  recurrence: IncomeRecurrence;
}

export interface UpdateIncome extends IncomeInput {
  scope: IncomeEditScope;
}

export interface MonthlyReport {
  month: string;
  expectedBills: number;
  paidExpenses: number;
  expectedIncomes: number;
  receivedIncomes: number;
  projectedBalance: number;
  actualBalance: number;
}

export interface Dashboard {
  pendingTotal: number;
  pendingThisMonth: number;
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
