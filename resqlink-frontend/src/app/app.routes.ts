import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: '',
    title: 'ResQLink – Ask for help, offer a hand',
    loadComponent: () => import('./pages/home/home.component').then(m => m.HomeComponent)
  },
  {
    path: 'beneficiary',
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'requests' },
      {
        path: 'new', title: 'Request help – ResQLink',
        loadComponent: () => import('./pages/beneficiary/request-form.component').then(m => m.RequestFormComponent)
      },
      {
        path: 'requests', title: 'My requests – ResQLink',
        loadComponent: () => import('./pages/beneficiary/my-requests.component').then(m => m.MyRequestsComponent)
      },
      {
        path: 'requests/:id/edit', title: 'Edit request – ResQLink',
        loadComponent: () => import('./pages/beneficiary/request-form.component').then(m => m.RequestFormComponent)
      },
      {
        path: 'requests/:id', title: 'Request and offers – ResQLink',
        loadComponent: () => import('./pages/beneficiary/request-offers.component').then(m => m.RequestOffersComponent)
      }
    ]
  },
  {
    path: 'volunteer',
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'requests' },
      {
        path: 'requests', title: 'Browse requests – ResQLink',
        loadComponent: () => import('./pages/volunteer/browse.component').then(m => m.BrowseComponent)
      },
      {
        path: 'requests/:id', title: 'Request details – ResQLink',
        loadComponent: () => import('./pages/volunteer/request-detail.component').then(m => m.VolunteerRequestDetailComponent)
      },
      {
        path: 'offers', title: 'My offers – ResQLink',
        loadComponent: () => import('./pages/volunteer/my-offers.component').then(m => m.MyOffersComponent)
      }
    ]
  },
  {
    path: 'association',
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'requests' },
      {
        path: 'requests',
        title: 'Association request management – ResQLink',
        loadComponent: () => import('./pages/association/requests.component').then(m => m.AssociationRequestsComponent)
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
    path: 'volunteers', title: 'Volunteers – ResQLink',
    loadComponent: () => import('./pages/volunteers/volunteers.component').then(m => m.VolunteersComponent)
  },
  { path: '**', redirectTo: '' }
];
