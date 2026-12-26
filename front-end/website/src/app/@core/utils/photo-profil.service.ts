import { AdherentService } from '../../../api/generated/adherents/services/adherent.service';
import { inject, Injectable } from '@angular/core';
import { NbAuthService } from '@nebular/auth';
import { BehaviorSubject, Observable, of, Subject } from 'rxjs';
import { catchError, distinctUntilChanged, map, mergeMap, shareReplay, switchMap, takeUntil, tap } from 'rxjs/operators';
import { Adherent } from '../../../api/generated/adherents/models/adherent';
import { TokenService } from './token.service';

export type ProfilPhoto = Pick<Adherent, 'id' | 'hasPhotoProfil'>;

@Injectable({ providedIn: 'root' })
export class PhotoProfilService {
  private readonly adherents = inject(AdherentService);
  private readonly token = inject(TokenService);
  private readonly active = new Map<string, Observable<string>>();
  private readonly versions = new BehaviorSubject(new Map<number, number>());
  private readonly queue = new Subject<() => Observable<unknown>>();

  constructor() {
    this.queue.pipe(mergeMap(run => run(), 6)).subscribe();
    inject(NbAuthService).onTokenChange().pipe(
      map(() => this.token.getIdAdherent()),
      distinctUntilChanged(),
    ).subscribe(() => this.versions.next(new Map()));
  }

  refresh(id: number): void {
    const versions = new Map(this.versions.value);
    versions.set(id, (versions.get(id) || 0) + 1);
    this.versions.next(versions);
  }

  watch(profile: ProfilPhoto, eager = false): Observable<string> {
    const id = Number(profile?.id);
    const viewer = this.token.getIdAdherent();
    if (!viewer || !Number.isSafeInteger(id) || id <= 0) {
      return of(null);
    }
    return this.versions.pipe(
      map(versions => this.token.getIdAdherent() === viewer ? versions.get(id) || 0 : -1),
      distinctUntilChanged(),
      switchMap(version => {
        if (version < 0 || (!eager && !version && profile.hasPhotoProfil === false)) {
          return of(null);
        }
        return this.load(id, viewer + "/" + id + "/" + version);
      }),
    );
  }

  private load(id: number, key: string): Observable<string> {
    const pending = this.active.get(key);
    if (pending) {
      return pending;
    }
    const photo = new Observable<string>(subscriber => {
      let url: string;
      const cancel = new Subject<void>();
      this.queue.next(() => {
        if (subscriber.closed) {
          return of(null);
        }
        return this.adherents.getUserPhoto({ idadh: id }).pipe(
          takeUntil(cancel),
          map(blob => blob.type === 'image/png' && blob.size > 0 ? URL.createObjectURL(blob) : null),
          catchError(() => of(null)),
          tap((value: string) => {
            url = value;
            subscriber.next(url);
          }),
        );
      });
      // Garder l'URL tant qu'au moins une vue affiche cette photo.
      return () => {
        cancel.next();
        if (url) {
          URL.revokeObjectURL(url);
        }
        this.active.delete(key);
      };
    }).pipe(shareReplay({ bufferSize: 1, refCount: true }));
    this.active.set(key, photo);
    return photo;
  }
}
