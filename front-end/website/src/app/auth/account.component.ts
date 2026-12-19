import { Component, DestroyRef, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import {
  NbAlertModule, NbButtonModule, NbCardModule, NbCheckboxModule, NbInputModule, NbLayoutModule,
} from '@nebular/theme';
import { Observable } from 'rxjs';
import { AuthentificationService } from '../../api/generated/authorization/services/authentification.service';

@Component({
  selector: 'ngx-account',
  templateUrl: './account.component.html',
  styleUrls: ['./account.component.scss'],
  imports: [
    FormsModule, RouterLink, NbLayoutModule, NbCardModule, NbInputModule,
    NbCheckboxModule, NbButtonModule, NbAlertModule,
  ],
})
export class AccountComponent {
  private readonly api = inject(AuthentificationService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly route = inject(ActivatedRoute).snapshot;
  readonly mode: 'activate' | 'request' | 'reset' = this.route.data.mode;
  private readonly id = Number(this.route.queryParamMap.get('id'));
  private readonly key = this.route.queryParamMap.get('key');
  private readonly mail = this.route.queryParamMap.get('mail');
  private readonly validLink = this.mode === 'request' ||
    (Number.isSafeInteger(this.id) && this.id > 0 &&
      !!(this.mode === 'activate' ? this.mail : this.key)?.trim());

  readonly title = {
    activate: 'Enregistrement de votre compte — ' + (this.mail || ''),
    request: 'Mot de passe oublié',
    reset: 'Changer de mot de passe',
  }[this.mode];
  readonly buttonLabel = {
    activate: 'Enregistrer',
    request: 'Demander la réinitialisation du mot de passe',
    reset: 'Valider le changement de mot de passe',
  }[this.mode];

  user = { email: '', password: '', confirmPassword: '', terms: false };
  submitted = false;
  requestSent = false;
  needsNewLink = this.mode === 'reset' && !this.validLink;
  error = this.validLink ? '' : 'Lien incomplet ou invalide. Vérifiez le lien reçu par courriel.';

  get canSubmit(): boolean {
    return this.validLink && !this.needsNewLink && !this.requestSent && (this.mode === 'request' ||
      (this.user.password === this.user.confirmPassword && (this.mode !== 'activate' || this.user.terms)));
  }

  submit(valid: boolean): void {
    if (!valid || !this.canSubmit || this.submitted) return;
    this.submitted = true;
    this.error = '';
    this.send().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => {
        if (this.mode === 'request') {
          this.submitted = false;
          this.requestSent = true;
          return;
        }
        this.router.navigateByUrl('/auth/login', { replaceUrl: true });
      },
      error: error => {
        this.submitted = false;
        this.needsNewLink = this.mode === 'reset' && error?.status === 403;
        this.error = this.needsNewLink
          ? 'Ce lien de réinitialisation est invalide ou a expiré. Veuillez demander un nouveau lien.'
          : 'La demande a échoué. Vérifiez vos informations et réessayez.';
      },
    });
  }

  private send(): Observable<unknown> {
    const password = this.user.password;
    switch (this.mode) {
      case 'request':
        return this.api.resetPassword({ body: { login: this.user.email } });
      case 'activate':
        return this.api.addAuthentification({ body: { idAdh: this.id, login: this.mail, password } });
      case 'reset':
        return this.api.valideResetPassword({
          idadh: this.id, body: { cleeValidation: this.key, password },
        });
    }
  }
}
