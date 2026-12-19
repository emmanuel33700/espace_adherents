import { Routes } from '@angular/router';
import { OAUTH_CALLBACK_PATH } from '../../framework/auth/strategies/oauth2/pkce-strategy';

const redirect = () => import('./auth-redirect.component').then(m => m.AuthRedirectComponent);
const account = () => import('./account.component').then(m => m.AccountComponent);

export const authRoutes: Routes = [
  { path: 'login', loadComponent: redirect },
  { path: OAUTH_CALLBACK_PATH, data: { oauthCallback: true }, loadComponent: redirect },
  { path: 'logout', data: { logout: true }, loadComponent: redirect },
  { path: 'register', data: { mode: 'activate' }, loadComponent: account },
  { path: 'requestreset', data: { mode: 'request' }, loadComponent: account },
  { path: 'validreinitpwd', data: { mode: 'reset' }, loadComponent: account },
  { path: '', redirectTo: 'login', pathMatch: 'full' },
];
