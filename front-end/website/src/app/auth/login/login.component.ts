import { Location } from '@angular/common';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { ActivatedRoute, ParamMap, Router } from '@angular/router';
import { NbAuthService } from '@nebular/auth';
import { forkJoin, of, Subject } from 'rxjs';
import { catchError, switchMap, takeUntil, tap } from 'rxjs/operators';

import { environment } from '../../../environments/environment';
import { PKCE_STRATEGY } from '../../../framework/auth/strategies/oauth2/pkce-strategy';
import { AdherentService } from '../../../api/generated/adherents/services/adherent.service';
import { SaisonService } from '../../../api/generated/utilitaire/services/saison.service';
import { LoggerService } from '../../@core/utils';
import { TokenService } from '../../@core/utils/token.service';

@Component({
    selector: 'ngx-playground-auth',
    templateUrl: './login.component.html',
    styleUrls: ['./login.component.scss'],
    standalone: false
})
export class LoginComponent implements OnInit, OnDestroy {
  errors: string[] = [];
  submitted = false;
  private readonly destroyed = new Subject<void>();

  constructor(
    private authService: NbAuthService,
    private route: ActivatedRoute,
    private router: Router,
    private location: Location,
    private adherentService: AdherentService,
    private saisonService: SaisonService,
    private loggerService: LoggerService,
    private tokenService: TokenService,
  ) {}

  ngOnInit(): void {
    const parent = this.route.parent.snapshot;
    if (parent.data.logout) {
      this.submitted = true;
      this.authService.logout(PKCE_STRATEGY).subscribe(() => {
        // Spring confirms logout with a CSRF-protected POST in the browser session.
        const logoutUrl = new URL('../logout', environment.endpoint_authorisation_serveur);
        window.location.replace(logoutUrl.href);
      });
    } else if (parent.data.oauthCallback) {
      this.location.replaceState('/auth/' + parent.routeConfig.path);
      this.login(parent.queryParamMap);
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

        return this.loadSession().pipe(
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

  private loadSession() {
    const id = this.tokenService.getIdAdherent();
    localStorage.setItem('ROLE', this.tokenService.getRoleAdherent());

    return forkJoin([
      this.adherentService.getAdherent({ idadh: id }).pipe(
        tap(adherent => localStorage.setItem('adherent', JSON.stringify(adherent))),
        catchError(error => {
          this.loggerService.error(error);
          return of(null);
        }),
      ),
      this.saisonService.getSaisonCourante().pipe(
        tap(saison => localStorage.setItem('id_annee_adhesion', String(saison.id))),
        catchError(error => {
          this.loggerService.error(error);
          return of(null);
        }),
      ),
    ]);
  }
}
