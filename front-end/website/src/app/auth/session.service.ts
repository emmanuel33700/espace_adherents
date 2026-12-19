import { Injectable } from '@angular/core';
import { forkJoin, of } from 'rxjs';
import { catchError, tap } from 'rxjs/operators';
import { AdherentService } from '../../api/generated/adherents/services/adherent.service';
import { SaisonService } from '../../api/generated/utilitaire/services/saison.service';
import { LoggerService } from '../@core/utils';
import { TokenService } from '../@core/utils/token.service';

@Injectable({ providedIn: 'root' })
export class SessionService {
  constructor(
    private adherentService: AdherentService,
    private saisonService: SaisonService,
    private loggerService: LoggerService,
    private tokenService: TokenService,
  ) {}

  load() {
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
