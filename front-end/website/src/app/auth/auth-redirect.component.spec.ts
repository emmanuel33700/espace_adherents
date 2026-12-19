import { Location } from '@angular/common';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { of } from 'rxjs';
import { AuthRedirectComponent } from './auth-redirect.component';
import { authRoutes } from './auth.routes';

it('traite le retour OAuth sur la route active et charge la session avant la navigation', () => {
  const routeConfig = authRoutes.find(r => r.path === 'callback');
  const queryParamMap = convertToParamMap({ code: 'test', state: 'test' });
  const route = { snapshot: { data: routeConfig.data, routeConfig, queryParamMap } } as ActivatedRoute;
  const auth = jasmine.createSpyObj('auth', ['authenticate', 'isAuthenticated']);
  const router = jasmine.createSpyObj('router', ['navigateByUrl']);
  const location = jasmine.createSpyObj<Location>('location', ['replaceState']);
  const session = jasmine.createSpyObj('session', ['load']);
  auth.authenticate.and.returnValue(of({
    isSuccess: () => true, getToken: () => ({}), getRedirect: () => '/pages',
  }));
  session.load.and.returnValue(of([]));
  auth.isAuthenticated.and.returnValue(of(true));
  const page = new AuthRedirectComponent(auth, route, router, location, session);
  page.ngOnInit();
  expect(location.replaceState).toHaveBeenCalledWith('/auth/callback');
  expect(auth.authenticate).toHaveBeenCalledWith('pkce', queryParamMap);
  expect(session.load).toHaveBeenCalledBefore(router.navigateByUrl);
  expect(router.navigateByUrl).toHaveBeenCalledWith('/pages', { replaceUrl: true });
  page.ngOnDestroy();
});
