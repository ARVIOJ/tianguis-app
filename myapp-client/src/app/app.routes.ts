import { Routes } from '@angular/router';
import { authSessionGuard } from '@core/guards/auth-session.guard';

export const routes: Routes = [
  { path: '', redirectTo: '/items', pathMatch: 'full' },
  {
    path: 'login',
    loadComponent: () => import('./pages/auth/login/login.component').then((c) => c.LoginComponent),
  },
  {
    path: 'items',
    canActivate: [authSessionGuard],
    loadComponent: () => import('./pages/items/items.component').then((c) => c.ItemsComponent),
  },
  {
    path: 'looks',
    canActivate: [authSessionGuard],
    loadComponent: () => import('./pages/looks/looks.component').then((c) => c.LooksComponent),
  },
  {
    path: 'analytics',
    canActivate: [authSessionGuard],
    loadComponent: () => import('./pages/analytics/analytics.component').then((c) => c.AnalyticsComponent),
  },
  {
    path: 'tianguis',
    canActivate: [authSessionGuard],
    loadComponent: () =>
      import('./pages/tianguis/tianguis.component').then((c) => c.TianguisComponent),
  },
  {
    path: 'closet-settings',
    canActivate: [authSessionGuard],
    loadComponent: () =>
      import('./pages/closet-settings/closet-settings.component').then((c) => c.ClosetSettingsComponent),
  },
  { path: '**', redirectTo: '/items' },
];
