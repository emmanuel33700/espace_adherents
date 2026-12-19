import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AuthentificationService } from '../../api/generated/authorization/services/authentification.service';
import { AccountComponent } from './account.component';
import { authRoutes } from './auth.routes';

describe('Parcours de compte', () => {
  function setup(path: string, params = {}) {
    const api = jasmine.createSpyObj('api', ['addAuthentification', 'resetPassword', 'valideResetPassword']);
    const router = jasmine.createSpyObj('router', ['navigateByUrl']);
    const snapshot = { data: authRoutes.find(r => r.path === path).data, queryParamMap: convertToParamMap(params) };
    TestBed.configureTestingModule({ providers: [
      { provide: AuthentificationService, useValue: api },
      { provide: Router, useValue: router },
      { provide: ActivatedRoute, useValue: { snapshot } },
    ] });
    const page = TestBed.runInInjectionContext(() => new AccountComponent());
    return { page, api, router };
  }

  it('exige la confirmation et les CGU pour activer le compte', () => {
    const { page, api } = setup('register', { id: '12', mail: 'test@example.org' });
    api.addAuthentification.and.returnValue(of(null));
    page.user.password = 'Exemple';
    page.submit(true);
    page.user.confirmPassword = 'Exemple';
    page.submit(true);
    expect(api.addAuthentification).not.toHaveBeenCalled();
    page.user.terms = true;
    page.submit(true);
    expect(api.addAuthentification).toHaveBeenCalledOnceWith({
      body: { idAdh: 12, login: 'test@example.org', password: 'Exemple' },
    });
  });

  it('permet de réessayer après une erreur', () => {
    const { page, api, router } = setup('requestreset');
    page.user.email = 'test@example.org';
    api.resetPassword.and.returnValues(throwError(() => new Error()), of(null));
    page.submit(true);
    expect(page.submitted).toBeFalse();
    expect(page.error).toBeTruthy();
    page.submit(true);
    expect(api.resetPassword).toHaveBeenCalledWith({ body: { login: page.user.email } });
    expect(router.navigateByUrl).toHaveBeenCalledWith('/auth/login', { replaceUrl: true });
  });

  it('refuse un lien sans clé', () => {
    const { page, api } = setup('validreinitpwd', { id: '12' });
    page.submit(true);
    expect(api.valideResetPassword).not.toHaveBeenCalled();
  });

  it('transmet la clé sans exiger une nouvelle acceptation des CGU', () => {
    const { page, api } = setup('validreinitpwd', { id: '12', key: 'test' });
    api.valideResetPassword.and.returnValue(of(null));
    page.user.password = page.user.confirmPassword = 'Exemple';
    page.submit(true);
    expect(api.valideResetPassword).toHaveBeenCalledOnceWith({
      idadh: 12, body: { cleeValidation: 'test', password: 'Exemple' },
    });
  });
});
