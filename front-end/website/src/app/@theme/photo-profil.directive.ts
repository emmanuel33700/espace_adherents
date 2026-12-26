import { Directive, effect, ElementRef, inject, input, OnDestroy, signal } from '@angular/core';
import { PhotoProfilService, ProfilPhoto } from '../@core/utils/photo-profil.service';

@Directive({ selector: '[ngxPhotoProfil]', exportAs: 'photoProfil', standalone: true })
export class PhotoProfilDirective implements OnDestroy {
  readonly ngxPhotoProfil = input<ProfilPhoto>();
  readonly url = signal<string>(null);
  private readonly visible = signal(typeof IntersectionObserver === 'undefined');
  private observer?: IntersectionObserver;

  constructor() {
    const photos = inject(PhotoProfilService);
    if (!this.visible()) {
      this.observer = new IntersectionObserver(entries => {
        if (entries.some(entry => entry.isIntersecting)) {
          this.visible.set(true);
          this.observer.disconnect();
        }
      }, { rootMargin: '200px' });
      this.observer.observe(inject(ElementRef).nativeElement);
    }
    effect(cleanup => {
      if (this.visible()) {
        this.url.set(null);
        const subscription = photos.watch(this.ngxPhotoProfil()).subscribe(url => this.url.set(url));
        cleanup(() => subscription.unsubscribe());
      }
    });
  }

  ngOnDestroy(): void {
    this.observer?.disconnect();
  }
}
