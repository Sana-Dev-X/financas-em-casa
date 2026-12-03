import { Routes } from '@angular/router';
import { adminGuard, authGuard } from './core/auth.guard';

export const routes: Routes = [
  {
    path: 'login',
    loadComponent: () => import('./auth/login').then(component => component.Login),
  },
  {
    path: '',
    loadComponent: () => import('./layout/shell').then(component => component.Shell),
    canActivate: [authGuard],
    children: [
      { path: 'dashboard', loadComponent: () => import('./dashboard/user-dashboard').then(component => component.UserDashboard) },
      { path: 'contas', loadComponent: () => import('./bills/bills-page').then(component => component.BillsPage) },
      { path: 'receitas', loadComponent: () => import('./incomes/incomes-page').then(component => component.IncomesPage) },
      { path: 'relatorios', loadComponent: () => import('./reports/reports-page').then(component => component.ReportsPage) },
      { path: 'aprovacoes', loadComponent: () => import('./approvals/approvals-page').then(component => component.ApprovalsPage) },
      { path: 'admin', canActivate: [adminGuard], loadComponent: () => import('./admin/admin-dashboard').then(component => component.AdminDashboardPage) },
      { path: 'admin/usuarios/:id', canActivate: [adminGuard], loadComponent: () => import('./admin/admin-user-detail').then(component => component.AdminUserDetail) },
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
    ],
  },
  { path: '**', redirectTo: '' },
];
