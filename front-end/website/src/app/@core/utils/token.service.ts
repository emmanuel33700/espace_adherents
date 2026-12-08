import { Injectable } from '@angular/core';
import { NbAuthOAuth2JWTToken, NbAuthService } from '@nebular/auth';

@Injectable()
export class TokenService {
  constructor(private authService: NbAuthService) {}

  getIdAdherent(): number {
    return Number(this.getClaim('idAdherent')) || 0;
  }

  getRoleAdherent(): string {
    const authorities = this.getClaim('authorities');
    const roles = typeof authorities === 'string' ? authorities.split(/[\s,\[\]]+/) : authorities;
    if (!Array.isArray(roles)) {
      return 'ADHERENT';
    }
    return ['ADMIN', 'CONSEIL', 'RES_ATELIER'].find(role =>
      roles.includes(role) || roles.includes('ROLE_' + role)) || 'ADHERENT';
  }

  private getClaim(name: string): any {
    let claim: any;
    this.authService.getToken().subscribe(token => {
      if (token instanceof NbAuthOAuth2JWTToken && token.getValue()) {
        const claims = token.getAccessTokenPayload();
        claim = claims[name] ?? token.getPayload()[name];
      }
    });
    return claim;
  }
}
