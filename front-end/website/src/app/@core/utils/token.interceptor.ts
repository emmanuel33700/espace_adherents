import { Injectable, Injector } from '@angular/core';
import { HttpEvent, HttpHandler, HttpInterceptor, HttpRequest } from '@angular/common/http';
import { Router } from '@angular/router';
import { NbAuthOAuth2JWTToken, NbAuthService, NbAuthToken } from '@nebular/auth';
import { Observable, of, throwError } from 'rxjs';
import { catchError, finalize, map, shareReplay, switchMap } from 'rxjs/operators';

import { environment } from '../../../environments/environment';
import { PKCE_STRATEGY } from '../../../framework/auth/strategies/oauth2/pkce-strategy';

const API_ROOTS = [
  environment.resource_adherents,
  environment.resource_authorization,
  environment.resource_utilitaire,
].map(root => root.replace(/\/$/, ''));

@Injectable()
export class TokenInterceptor implements HttpInterceptor {
  private renewal: { accessToken: string; result: Observable<NbAuthToken> };

  constructor(private authService: NbAuthService, private injector: Injector) {}

  intercept(request: HttpRequest<any>, next: HttpHandler): Observable<HttpEvent<any>> {
    if (!API_ROOTS.some(root => request.url === root || request.url.startsWith(root + '/') ||
        request.url.startsWith(root + '?')) || request.headers.has('Authorization')) {
      return next.handle(request);
    }

    return this.authService.getToken().pipe(
      switchMap(token => {
        if (!token.getValue()) {
          return next.handle(request).pipe(
            catchError(error => {
              if (error.status === 401) {
                const router = this.injector.get(Router);
                if (router.isActive('/pages', false)) {
                  router.navigateByUrl('/auth/login', { replaceUrl: true });
                }
              }
              return throwError(error);
            }),
          );
        }

        return this.usableToken(token).pipe(
          switchMap(usable => {
            if (!usable) {
              this.requireLogin(token);
              return throwError(new Error('Votre session a expiré. Veuillez vous reconnecter.'));
            }

            const authenticated = request.clone({
              setHeaders: { Authorization: 'Bearer ' + usable.getValue() },
            });
            return next.handle(authenticated).pipe(
              catchError(error => {
                if (error.status === 401) {
                  this.requireLogin(usable);
                }
                return throwError(error);
              }),
            );
          }),
        );
      }),
    );
  }

  private usableToken(token: NbAuthToken): Observable<NbAuthToken> {
    if (token.getOwnerStrategyName() !== PKCE_STRATEGY) {
      return of(null);
    }
    if (token.isValid()) {
      return of(token);
    }
    if (!(token instanceof NbAuthOAuth2JWTToken) || !token.getRefreshToken()) {
      return of(null);
    }

    const accessToken = token.getValue();
    if (this.renewal && this.renewal.accessToken === accessToken) {
      return this.renewal.result;
    }

    const renewal = {
      accessToken,
      result: this.authService.refreshToken(PKCE_STRATEGY, token).pipe(
        map(result => result.isSuccess() ? result.getToken() : null),
        finalize(() => {
          if (this.renewal === renewal) {
            this.renewal = undefined;
          }
        }),
        shareReplay({ bufferSize: 1, refCount: false }),
      ),
    };
    this.renewal = renewal;
    return renewal.result;
  }

  private requireLogin(rejected: NbAuthToken): void {
    this.authService.getToken().pipe(
      switchMap(current => current.getValue() === rejected.getValue()
        ? this.authService.logout(PKCE_STRATEGY)
        : of(null)),
    ).subscribe(result => {
      if (result) {
        this.injector.get(Router).navigateByUrl('/auth/login', { replaceUrl: true });
      }
    });
  }
}
