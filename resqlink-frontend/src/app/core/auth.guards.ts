import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';
import { UserRole } from './models';
import { ToastService } from './toast.service';

export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const toast = inject(ToastService);

  if (auth.isAuthenticated()) {
    return true;
  }

  toast.info('Please sign in to continue.');
  return router.createUrlTree(['/login'], {
    queryParams: { returnUrl: state.url }
  });
};

export function roleGuard(...allowedRoles: UserRole[]): CanActivateFn {
  return (_route, state) => {
    const auth = inject(AuthService);
    const router = inject(Router);
    const toast = inject(ToastService);

    if (!auth.isAuthenticated()) {
      toast.info('Please sign in to continue.');
      return router.createUrlTree(['/login'], {
        queryParams: { returnUrl: state.url }
      });
    }

    const currentRole = auth.role();
    if (currentRole && allowedRoles.includes(currentRole)) {
      return true;
    }

    toast.error('You do not have permission to access this area.');
    return router.createUrlTree([auth.roleHomeRoute(currentRole)]);
  };
}
