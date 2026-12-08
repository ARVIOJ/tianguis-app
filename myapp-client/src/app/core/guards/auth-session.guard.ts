import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { CookieService } from 'ngx-cookie-service';
import { map, of } from 'rxjs';
import { ClosetContextService } from '@services/closet-context.service';
import { OrganizationService } from '@services/organization.service';

/**
 * Si no hay accessToken en cookies, manda a /login. Ademas, la primera vez que
 * navega tras un login o un refresh de pagina, carga a que closets tiene
 * acceso el usuario -- sin eso el interceptor no tendria que X-Closet-Id
 * mandar en la primera peticion.
 */
export const authSessionGuard: CanActivateFn = () => {
  const cookies = inject(CookieService);
  const router = inject(Router);
  const closetContext = inject(ClosetContextService);
  const organizationService = inject(OrganizationService);

  if (!cookies.check('accessToken')) {
    router.navigateByUrl('/login');
    return of(false);
  }

  if (closetContext.organizations().length > 0) return of(true);

  return organizationService.mine().pipe(
    map((res) => {
      closetContext.setOrganizations(res.data);
      return true;
    })
  );
};
