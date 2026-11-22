import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';
import { ToastService } from './toast.service';

let handlingUnauthorized = false;

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const toast = inject(ToastService);

  const token = auth.token();
  const isApiRequest = req.url.startsWith('/api/');
  const requestWithAuth = token && isApiRequest
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;

  return next(requestWithAuth).pipe(
    catchError((err: unknown) => {
      const isPublicAuth =
        req.url.includes('/api/auth/login') || req.url.includes('/api/auth/register');

      if (err instanceof HttpErrorResponse && err.status === 401 && !isPublicAuth) {
        const hadToken = !!auth.token();
        auth.logout(false);
        if (!handlingUnauthorized && (hadToken || !router.url.startsWith('/login'))) {
          handlingUnauthorized = true;
          toast.error('Your session has expired. Please sign in again.');
          void router.navigate(['/login']);
          setTimeout(() => { handlingUnauthorized = false; }, 1000);
        }
      }

      return throwError(() => err);
    })
  );
};
