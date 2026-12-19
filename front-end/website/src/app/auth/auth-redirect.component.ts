import { CommonModule, Location } from '@angular/common';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { RouterLink, ActivatedRoute, ParamMap, Router } from '@angular/router';
import { NbAuthModule, NbAuthService } from '@nebular/auth';
import { of, Subject } from 'rxjs';
import { switchMap, takeUntil, tap } from 'rxjs/operators';

import { environment } from '../../environments/environment';
import { PKCE_STRATEGY } from '../../framework/auth/strategies/oauth2/pkce-strategy';
import { SessionService } from './session.service';
import { NbAlertModule, NbButtonModule, NbCardModule, NbLayoutModule } from '@nebular/theme';

@Component({
    selector: 'ngx-auth-redirect',
    templateUrl: './auth-redirect.component.html',
    styleUrls: ['./auth-redirect.component.scss'],
    imports: [CommonModule, RouterLink, NbAuthModule, NbAlertModule, NbButtonModule, NbCardModule, NbLayoutModule]
})
export class AuthRedirectComponent implements OnInit, OnDestroy {
  errors: string[] = [];
  submitted = false;
  private readonly destroyed = new Subject<void>();

  constructor(
    private authService: NbAuthService,
    private route: ActivatedRoute,
    private router: Router,
    private location: Location,
    private session: SessionService,
  ) {}

  ngOnInit(): void {
    const snapshot = this.route.snapshot;
    if (snapshot.data.logout) {
      this.submitted = true;
      this.authService.logout(PKCE_STRATEGY).subscribe(() => {
        // Spring confirms logout with a CSRF-protected POST in the browser session.
        const logoutUrl = new URL('../logout', environment.endpoint_authorisation_serveur);
        window.location.replace(logoutUrl.href);
      });
    } else if (snapshot.data.oauthCallback) {
      this.location.replaceState('/auth/' + snapshot.routeConfig.path);
      this.login(snapshot.queryParamMap);
    } else {
      this.login();
    }
  }

  ngOnDestroy(): void {
    this.destroyed.next();
    this.destroyed.complete();
  }

  login(callback?: ParamMap): void {
    this.errors = [];
    this.submitted = true;

    this.authService.authenticate(PKCE_STRATEGY, callback).pipe(
      switchMap(result => {
        if (!result.isSuccess()) {
          this.errors = result.getErrors();
          this.submitted = false;
          return of(null);
        }
        if (!result.getToken()) {
          return of(null);
        }

        return this.session.load().pipe(
          switchMap(() => this.authService.isAuthenticated()),
          tap(authenticated => {
            if (authenticated) {
              this.router.navigateByUrl(result.getRedirect(), { replaceUrl: true });
            }
          }),
        );
      }),
      takeUntil(this.destroyed),
    ).subscribe();
  }
}
