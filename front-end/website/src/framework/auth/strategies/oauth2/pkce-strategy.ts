import { HttpBackend, HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Inject, Injectable } from '@angular/core';
import { ParamMap } from '@angular/router';
import { NbAuthOAuth2JWTToken, NbAuthResult, NbAuthStrategy } from '@nebular/auth';
import { NB_WINDOW } from '@nebular/theme';
import { defer, from, Observable, of } from 'rxjs';
import { catchError, map } from 'rxjs/operators';

export const PKCE_STRATEGY = 'pkce';
export const OAUTH_CALLBACK_PATH = 'callback';

export interface PkceOptions {
  baseEndpoint: string;
  clientId: string;
  redirectUri: string;
  scope: string;
}

interface PkceTransaction {
  state: string;
  verifier: string;
  redirectUri: string;
  expiresAt: number;
}

const TRANSACTION_KEY = 'espace-adherents.pkce';
const LOGIN_ERROR = 'La connexion a échoué. Veuillez réessayer.';

@Injectable()
export class PkceStrategy extends NbAuthStrategy {
  protected defaultOptions = { name: PKCE_STRATEGY, token: { class: NbAuthOAuth2JWTToken } };
  private readonly http: HttpClient;
  private generation = 0;

  constructor(backend: HttpBackend, @Inject(NB_WINDOW) private browser: Window) {
    super();
    this.http = new HttpClient(backend);
  }

  static setup(options: PkceOptions): [typeof PkceStrategy, PkceOptions & { name: string }] {
    return [PkceStrategy, { ...options, name: PKCE_STRATEGY }];
  }

  authenticate(callback?: ParamMap): Observable<NbAuthResult> {
    return defer(() => callback ? this.exchangeCode(callback) : from(this.redirect())).pipe(
      catchError(() => of(this.failure(callback
        ? 'Impossible de reprendre la demande de connexion dans cet onglet. Relancez la connexion.'
        : 'Impossible de préparer la redirection vers le serveur de connexion. Vérifiez que le stockage de session est disponible.'))),
    );
  }

  refreshToken(token: NbAuthOAuth2JWTToken): Observable<NbAuthResult> {
    const refreshToken = token && token.getRefreshToken();
    if (!refreshToken) {
      return of(this.failure('Votre session a expiré. Veuillez vous reconnecter.'));
    }

    return this.requestToken({
      grant_type: 'refresh_token',
      refresh_token: refreshToken,
    }, refreshToken);
  }

  logout(): Observable<NbAuthResult> {
    ++this.generation;
    this.browser.sessionStorage.removeItem(TRANSACTION_KEY);
    this.clearMemberData();
    return of(new NbAuthResult(true));
  }

  register(): Observable<NbAuthResult> {
    return of(this.failure('Utilisez la page de création de compte.'));
  }

  requestPassword(): Observable<NbAuthResult> {
    return of(this.failure('Utilisez la page de réinitialisation du mot de passe.'));
  }

  resetPassword(): Observable<NbAuthResult> {
    return this.requestPassword();
  }

  private async redirect(): Promise<NbAuthResult> {
    if (!this.browser.crypto?.subtle) {
      return this.failure('La connexion nécessite un contexte sécurisé. Ouvrez le site en HTTPS ou utilisez localhost en développement.');
    }

    const generation = this.generation;
    const verifier = this.randomValue();
    const state = this.randomValue();
    const digest = await this.browser.crypto.subtle.digest('SHA-256', new TextEncoder().encode(verifier));
    const redirectUri = this.getOption('redirectUri') ||
      new URL('auth/' + OAUTH_CALLBACK_PATH, this.browser.document.baseURI).href;
    const authorizeUrl = new URL(this.endpoint('authorize'));
    const params = new URLSearchParams({
      response_type: 'code',
      client_id: this.getOption('clientId'),
      redirect_uri: redirectUri,
      scope: this.getOption('scope'),
      state,
      code_challenge: this.base64Url(new Uint8Array(digest)),
      code_challenge_method: 'S256',
    });

    if (generation !== this.generation) {
      return this.failure(LOGIN_ERROR);
    }

    const transaction: PkceTransaction = { state, verifier, redirectUri, expiresAt: Date.now() + 10 * 60 * 1000 };
    this.browser.sessionStorage.setItem(TRANSACTION_KEY, JSON.stringify(transaction));
    authorizeUrl.search = params.toString();
    this.browser.location.assign(authorizeUrl.href);
    return new NbAuthResult(true);
  }

  private exchangeCode(callback: ParamMap): Observable<NbAuthResult> {
    const stored = this.browser.sessionStorage.getItem(TRANSACTION_KEY);
    this.browser.sessionStorage.removeItem(TRANSACTION_KEY);
    const transaction: PkceTransaction = stored ? JSON.parse(stored) : null;

    if (!transaction || transaction.expiresAt <= Date.now() ||
        callback.getAll('state').length !== 1 || callback.get('state') !== transaction.state) {
      return of(this.failure('La demande de connexion a expiré ou est invalide. Veuillez réessayer.'));
    }
    if (callback.has('error')) {
      return of(this.failure('Le serveur d’autorisation a refusé la demande de connexion.'));
    }
    if (callback.getAll('code').length !== 1 || !callback.get('code')) {
      return of(this.failure('Le serveur d’autorisation n’a pas renvoyé de code de connexion valide.'));
    }

    return this.requestToken({
      grant_type: 'authorization_code',
      code: callback.get('code'),
      code_verifier: transaction.verifier,
      redirect_uri: transaction.redirectUri,
    }).pipe(
      map(result => {
        if (result.isSuccess()) {
          this.clearMemberData();
        }
        return result;
      }),
    );
  }

  private clearMemberData(): void {
    [
      'adherent', 'ROLE', 'id_annee_adhesion', 'adh_selected', 'id_adh_selected',
      'evenement_selected', 'id_evenement_selected', 'mailinglist_selected', 'id_mailinglist_selected',
    ].forEach(key => this.browser.localStorage.removeItem(key));
  }

  private requestToken(params: Record<string, string>, previousRefreshToken?: string): Observable<NbAuthResult> {
    const generation = this.generation;
    const body = new URLSearchParams({ ...params, client_id: this.getOption('clientId') });

    return this.http.post(this.endpoint('token'), body.toString(), {
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    }).pipe(
      map(response => {
        if (generation !== this.generation) {
          return this.failure(LOGIN_ERROR);
        }
        const token = this.createToken<NbAuthOAuth2JWTToken>(response, true);
        if (previousRefreshToken && !token.getRefreshToken()) {
          token.setRefreshToken(previousRefreshToken);
        }
        return new NbAuthResult(true, null, '/pages/dashboard', [], [], token);
      }),
      catchError(error => {
        if (error instanceof HttpErrorResponse && error.status === 0) {
          return of(this.failure('Le navigateur n’a pas pu joindre le serveur de jetons. Vérifiez le réseau et la configuration CORS.'));
        }
        if (error instanceof HttpErrorResponse && error.status >= 400) {
          return of(this.failure(`Le serveur de jetons a refusé l’échange (HTTP ${error.status}).`));
        }
        return of(this.failure('Le serveur d’autorisation n’a pas renvoyé de jeton utilisable.'));
      }),
    );
  }

  private endpoint(action: string): string {
    return this.getOption('baseEndpoint').replace(/\/$/, '') + '/' + action;
  }

  private randomValue(): string {
    return this.base64Url(this.browser.crypto.getRandomValues(new Uint8Array(32)));
  }

  private base64Url(bytes: Uint8Array): string {
    return this.browser.btoa(String.fromCharCode(...Array.from(bytes)))
      .replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  }

  private failure(message: string): NbAuthResult {
    return new NbAuthResult(false, null, null, [message]);
  }
}
