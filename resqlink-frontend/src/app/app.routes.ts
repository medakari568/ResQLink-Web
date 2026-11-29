import { Routes } from '@angular/router';
import { authGuard, roleGuard } from './core/auth.guards';

export const routes: Routes = [
  {
    path: '',
    title: 'ResQLink – Ask for help, offer a hand',
    loadComponent: () => import('./pages/home/home.component').then(m => m.HomeComponent)
  },
  {
    path: 'login',
    title: 'Sign in – ResQLink',
    loadComponent: () => import('./pages/auth/login.component').then(m => m.LoginComponent)
  },
  {
    path: 'register',
    title: 'Create account – ResQLink',
    loadComponent: () => import('./pages/auth/register.component').then(m => m.RegisterComponent)
  },
  {
    path: 'forgot-password',
    title: 'Forgot password – ResQLink',
    loadComponent: () => import('./pages/auth/forgot-password.component').then(m => m.ForgotPasswordComponent)
  },
  {
    path: 'reset-password',
    title: 'Reset password – ResQLink',
    loadComponent: () => import('./pages/auth/forgot-password.component').then(m => m.ForgotPasswordComponent)
  },
  {
    path: 'profile',
    title: 'My profile – ResQLink',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/profile/profile.component').then(m => m.ProfileComponent)
  },
  {
    path: 'admin',
    title: 'Admin control center – ResQLink',
    canActivate: [roleGuard('ADMIN')],
    loadComponent: () => import('./pages/admin/admin-dashboard.component').then(m => m.AdminDashboardComponent)
  },
  {
    path: 'beneficiary',
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'requests' },
      {
        path: 'new',
        title: 'Request help – ResQLink',
        canActivate: [authGuard],
        loadComponent: () => import('./pages/beneficiary/request-form.component').then(m => m.RequestFormComponent)
      },
      {
        path: 'requests',
        title: 'My requests – ResQLink',
        canActivate: [authGuard],
        loadComponent: () => import('./pages/beneficiary/my-requests.component').then(m => m.MyRequestsComponent)
      },
      {
        path: 'requests/:id/edit',
        title: 'Edit request – ResQLink',
        canActivate: [authGuard],
        loadComponent: () => import('./pages/beneficiary/request-form.component').then(m => m.RequestFormComponent)
      },
      {
        path: 'requests/:id',
        title: 'Request and offers – ResQLink',
        loadComponent: () => import('./pages/beneficiary/request-offers.component').then(m => m.RequestOffersComponent)
      }
    ]
  },
  {
    path: 'volunteer',
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'requests' },
      {
        path: 'requests',
        title: 'Browse requests – ResQLink',
        loadComponent: () => import('./pages/volunteer/browse.component').then(m => m.BrowseComponent)
      },
      {
        path: 'requests/:id',
        title: 'Request details – ResQLink',
        loadComponent: () => import('./pages/volunteer/request-detail.component').then(m => m.VolunteerRequestDetailComponent)
      },
      {
        path: 'offers',
        title: 'My offers – ResQLink',
        canActivate: [roleGuard('VOLUNTEER', 'ADMIN')],
        loadComponent: () => import('./pages/volunteer/my-offers.component').then(m => m.MyOffersComponent)
      },
      {
        path: 'history',
        title: 'Intervention history – ResQLink',
        canActivate: [roleGuard('VOLUNTEER', 'ADMIN')],
        loadComponent: () => import('./pages/volunteer/history.component').then(m => m.VolunteerHistoryComponent)
      }
    ]
  },
  {
    path: 'conversations/:id',
    title: 'Help conversation – ResQLink',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/conversations/conversation.component').then(m => m.ConversationComponent)
  },
  {
    path: 'association',
    canActivate: [roleGuard('COORDINATOR', 'ADMIN')],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'requests' },
      {
        path: 'requests',
        title: 'Association request management – ResQLink',
        loadComponent: () => import('./pages/association/requests.component').then(m => m.AssociationRequestsComponent)
      },
      {
        path: 'statistics',
        title: 'Association statistics – ResQLink',
        loadComponent: () => import('./pages/association/statistics.component').then(m => m.AssociationStatisticsComponent)
      },
      {
        path: 'requests/new',
        title: 'Create association request – ResQLink',
        loadComponent: () => import('./pages/beneficiary/request-form.component').then(m => m.RequestFormComponent)
      },
      {
        path: 'requests/:id/edit',
        title: 'Edit association request – ResQLink',
        loadComponent: () => import('./pages/beneficiary/request-form.component').then(m => m.RequestFormComponent)
      }
    ]
  },
  {
    path: 'volunteers',
    title: 'Volunteers – ResQLink',
    loadComponent: () => import('./pages/volunteers/volunteers.component').then(m => m.VolunteersComponent)
  },
  {
    path: 'playground',
    title: 'Design & Motion Playground – ResQLink',
    loadComponent: () => import('./pages/playground/playground.component').then(m => m.PlaygroundComponent)
  },
  { path: '**', redirectTo: '' }
];
