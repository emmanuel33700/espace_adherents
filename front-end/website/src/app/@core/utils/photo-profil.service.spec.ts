import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { NbAuthService } from '@nebular/auth';
import { of } from 'rxjs';
import { ApiConfiguration } from '../../../api/generated/adherents/api-configuration';
import { AdherentService } from '../../../api/generated/adherents/services/adherent.service';
import { PhotoProfilService } from './photo-profil.service';
import { TokenService } from './token.service';

describe('PhotoProfilService', () => {
  it('charge la fiche malgré un indicateur négatif et partage le GET avec le bandeau', () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(), provideHttpClientTesting(), AdherentService,
        { provide: ApiConfiguration, useValue: { rootUrl: '/api' } },
        { provide: TokenService, useValue: { getIdAdherent: () => 42 } },
        { provide: NbAuthService, useValue: { onTokenChange: () => of(null) } },
      ],
    });
    const photos = TestBed.inject(PhotoProfilService);
    const http = TestBed.inject(HttpTestingController);
    const profile = { id: 42, hasPhotoProfil: false };
    const list = photos.watch(profile).subscribe();
    http.expectNone('/api/adherent/42/photo');
    const detail = photos.watch(profile, true).subscribe();
    const header = photos.watch({ id: 42 }, true).subscribe();
    const request = http.expectOne({ method: 'GET', url: '/api/adherent/42/photo' });
    expect(request.request.responseType).toBe('blob');
    request.flush(new Blob(['photo'], { type: 'image/png' }));
    list.unsubscribe();
    detail.unsubscribe();
    header.unsubscribe();
    http.verify();
  });
});
