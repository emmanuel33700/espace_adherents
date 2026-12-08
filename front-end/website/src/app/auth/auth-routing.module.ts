import {RouterModule, Routes} from '@angular/router';
import { NgModule } from '@angular/core';

import { AuthComponent } from './auth.component';
import { OAUTH_CALLBACK_PATH } from '../../framework/auth/strategies/oauth2/pkce-strategy';




const loginModule = () => import('./login/login.module').then(m => m.LoginModule);

const routes: Routes = [{
  path: '',
  component: AuthComponent,
  children: [
    {
      path: 'login',
      loadChildren: loginModule,
    },
    {
      path: OAUTH_CALLBACK_PATH,
      data: { oauthCallback: true },
      loadChildren: loginModule,
    },
    {
      path: 'logout',
      data: { logout: true },
      loadChildren: loginModule,
    },
    {
      path: 'register',
      loadChildren: () => import('./register/register.module')
        .then(m => m.RegisterModule),
    },
    {
      path: 'requestreset',
      loadChildren: () => import('./requestreset/requestreset.module')
        .then(m => m.RequestresetModule),
    },
    {
      path: 'validreinitpwd',
      loadChildren: () => import('./reset/reset.module')
        .then(m => m.ResetModule),
    },
    {
      path: '',
      redirectTo: 'login',
      pathMatch: 'full',
    },
  ],
}];


@NgModule({
  imports: [RouterModule.forChild(routes)],
  exports: [RouterModule],
})
export class AuthRoutingModule {
}
