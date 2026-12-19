import { NO_ERRORS_SCHEMA } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, DefaultUrlSerializer, provideRouter, Router, RouterLink } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';
import { AuthentificationService } from '../../api/generated/authorization/services/authentification.service';
import { AccountComponent } from './account.component';
import { authRoutes } from './auth.routes';

describe('Parcours de compte', () => {
  function setup(path: string, params = {}) {
    const api = jasmine.createSpyObj('api', ['addAuthentification', 'resetPassword', 'valideResetPassword']);
    const snapshot = { data: authRoutes.find(r => r.path === path).data, queryParamMap: convertToParamMap(params) };
    TestBed.configureTestingModule({ providers: [
      { provide: AuthentificationService, useValue: api },
      provideRouter([]),
      { provide: ActivatedRoute, useValue: { snapshot } },
    ] }).overrideComponent(AccountComponent, {
      set: { imports: [FormsModule, RouterLink], schemas: [NO_ERRORS_SCHEMA] },
    });
    const router = TestBed.inject(Router);
    spyOn(router, 'navigateByUrl');
    const fixture = TestBed.createComponent(AccountComponent);
    const page = fixture.componentInstance;
    function find(selector: string): HTMLElement {
      fixture.detectChanges();
      return fixture.nativeElement.querySelector(selector);
    }
    return { page, api, router, find };
  }

  it('exige la confirmation et les CGU pour activer le compte', () => {
    const params = new DefaultUrlSerializer().parse('/auth/register?id=12&mail=test%2Bclub%40example.org').queryParams;
    const { page, api, router } = setup('register', params);
    api.addAuthentification.and.returnValue(of(null));
    page.user.password = 'Exemple';
    page.submit(true);
    page.user.confirmPassword = 'Exemple';
    page.submit(true);
    expect(api.addAuthentification).not.toHaveBeenCalled();
    page.user.terms = true;
    page.submit(true);
    expect(api.addAuthentification).toHaveBeenCalledOnceWith({
      body: { idAdh: 12, login: 'test+club@example.org', password: 'Exemple' },
    });
    expect(router.navigateByUrl).toHaveBeenCalledWith('/auth/login', { replaceUrl: true });
  });

  it('conserve une erreur générique en activation sur un 403', () => {
    const { page, api } = setup('register', { id: '12', mail: 'test@example.org' });
    api.addAuthentification.and.returnValue(throwError(() => ({ status: 403 })));
    page.user.password = page.user.confirmPassword = 'Exemple';
    page.user.terms = true;
    page.submit(true);
    expect(page.error).toContain('La demande a échoué');
    expect(page.needsNewLink).toBeFalse();
    expect(page.submitted).toBeFalse();
  });

  it('permet de réessayer après une erreur', () => {
    const { page, api, router, find } = setup('requestreset');
    page.user.email = 'test@example.org';
    const pending = new Subject<void>();
    api.resetPassword.and.returnValues(throwError(() => new Error()), pending);
    page.submit(true);
    expect(page.submitted).toBeFalse();
    expect(find('[role=alert]').textContent).toContain('La demande a échoué');
    expect(find('form')).toBeTruthy();
    page.submit(true);
    expect(page.submitted).toBeTrue();
    page.submit(true);
    expect(api.resetPassword).toHaveBeenCalledWith({ body: { login: page.user.email } });
    expect(api.resetPassword).toHaveBeenCalledTimes(2);
    pending.next();
    pending.complete();
    expect(find('form')).toBeNull();
    expect(find('[role=status]').textContent.trim()).toBe(
      'Si un compte correspond à cette adresse électronique, un courriel de réinitialisation vous sera envoyé.');
    expect(router.navigateByUrl).not.toHaveBeenCalled();
    expect(find('a').textContent).toBe('Retour à la connexion');
    expect(find('a').getAttribute('href')).toBe('/auth/login');
  });

  it('propose un nouveau lien après un refus de la clé', () => {
    const { page, api, find } = setup('validreinitpwd', { id: '12', key: 'test' });
    api.valideResetPassword.and.returnValue(throwError(() => ({ status: 403 })));
    page.user.password = page.user.confirmPassword = 'Exemple';
    page.submit(true);
    expect(find('[role=alert]').textContent).toBe(
      'Ce lien de réinitialisation est invalide ou a expiré. Veuillez demander un nouveau lien.');
    expect(find('a').textContent).toBe('Demander un nouveau lien');
    expect(find('a').getAttribute('href')).toBe('/auth/requestreset');
  });

  it('refuse un lien sans clé', () => {
    const { page, api, find } = setup('validreinitpwd', { id: '12' });
    expect(find('a').getAttribute('href')).toBe('/auth/requestreset');
    page.submit(true);
    expect(api.valideResetPassword).not.toHaveBeenCalled();
  });

  it('transmet la clé sans exiger une nouvelle acceptation des CGU', () => {
    const { page, api, router } = setup('validreinitpwd', { id: '12', key: 'test' });
    api.valideResetPassword.and.returnValues(throwError(() => ({ status: 500 })), of(null));
    page.user.password = page.user.confirmPassword = 'Exemple';
    page.submit(true);
    expect(page.error).toContain('La demande a échoué');
    expect(page.submitted).toBeFalse();
    page.submit(true);
    expect(router.navigateByUrl).toHaveBeenCalledWith('/auth/login', { replaceUrl: true });
    expect(api.valideResetPassword).toHaveBeenCalledTimes(2);
    expect(api.valideResetPassword).toHaveBeenCalledWith({
      idadh: 12, body: { cleeValidation: 'test', password: 'Exemple' },
    });
  });
});
