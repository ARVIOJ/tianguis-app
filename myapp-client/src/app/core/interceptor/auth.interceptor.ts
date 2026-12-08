import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { CookieService } from 'ngx-cookie-service';
import { catchError, switchMap, throwError } from 'rxjs';
import { environment } from '@env/environment';
import { AuthService } from '@services/auth.service';
import { ClosetContextService } from '@services/closet-context.service';

/**
 * Agrega el Authorization Bearer y el X-Closet-Id a cada request hacia el
 * backend, y si responde 401 intenta refrescar el token una vez y reintenta
 * la request original.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith(environment.baseService) || req.url.includes('/auth/')) {
    return next(req);
  }

  const cookies = inject(CookieService);
  const authService = inject(AuthService);
  const closetContext = inject(ClosetContextService);

  const buildHeaders = () => {
    const headers: Record<string, string> = { Authorization: `Bearer ${cookies.get('accessToken')}` };
    const closetId = closetContext.currentClosetId();
    if (closetId !== null) headers['X-Closet-Id'] = String(closetId);
    return headers;
  };

  const authorized = req.clone({ setHeaders: buildHeaders() });

  return next(authorized).pipe(
    catchError((error) => {
      if (error.status !== 401) return throwError(() => error);

      return authService.refresh().pipe(
        switchMap(() => {
          const retried = req.clone({ setHeaders: buildHeaders() });
          return next(retried);
        }),
        catchError((refreshError) => throwError(() => refreshError))
      );
    })
  );
};
